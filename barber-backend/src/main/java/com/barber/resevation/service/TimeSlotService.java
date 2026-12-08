package com.barber.resevation.service;

import com.barber.resevation.dto.request.CreateTimeSlotRequest;
import com.barber.resevation.dto.response.TimeSlotResponse;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.entity.TimeSlot;
import com.barber.resevation.exception.ForbiddenOperationException;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AppointmentRepository;
import com.barber.resevation.repository.BarberRepository;
import com.barber.resevation.repository.ShopRepository;
import com.barber.resevation.repository.TimeSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TimeSlotService {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");

    private final TimeSlotRepository timeSlotRepository;
    private final ShopRepository shopRepository;
    private final BarberRepository barberRepository;
    private final AppointmentRepository appointmentRepository;

    @Transactional(readOnly = true)
    public List<TimeSlotResponse> getAvailableSlots(Long shopId, Long barberId, LocalDate date) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        if (!shop.isActive()) {
            return Collections.emptyList();
        }

        Barber barber = barberRepository.findByIdAndShopIdAndDeletedFalse(barberId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Çalışan bulunamadı."));

        if (!barber.isActive() || barber.isOnLeaveOn(date)) {
            return Collections.emptyList();
        }

        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();
        if (date.isBefore(today)) {
            return Collections.emptyList();
        }
        LocalTime nowTime = now.toLocalTime();

        return timeSlotRepository
                .findByShopIdAndBarberIdAndSlotDateAndActiveTrueOrderByStartTimeAsc(
                        shopId, barberId, date)
                .stream()
                .filter(slot -> !date.equals(today) || !slot.getStartTime()
                        .isBefore(nowTime))
                .map(TimeSlotResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TimeSlotResponse> getSlotsForAdmin(Long shopId, LocalDate startDate, LocalDate endDate, Long barberId) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > 93) {
            throw new IllegalArgumentException("Tek seferde en fazla 93 günlük slot sorgulanabilir.");
        }
        List<TimeSlot> slots = (barberId != null)
                ? timeSlotRepository.findByShopIdAndBarberIdAndActiveTrueAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
                shopId, barberId, startDate, endDate)
                : timeSlotRepository.findByShopIdAndActiveTrueAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
                shopId, startDate, endDate);
        return slots.stream()
                .map(TimeSlotResponse::from)
                .toList();
    }

    @Transactional
    public TimeSlotResponse createSlot(Long shopId, Long barberId, CreateTimeSlotRequest request) {
        if (!request.getEndTime()
                .isAfter(request.getStartTime())) {
            throw new IllegalArgumentException("Bitiş saati, başlangıç saatinden sonra olmalıdır.");
        }
        if (LocalDateTime.of(request.getSlotDate(), request.getStartTime())
                .isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate slot oluşturulamaz.");
        }

        Barber barber = barberRepository.findByIdAndShopIdAndDeletedFalseForUpdate(barberId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Çalışan bulunamadı."));

        if (!barber.isActive()) {
            throw new IllegalArgumentException("Pasif çalışan için slot oluşturulamaz.");
        }
        if (barber.isOnLeaveOn(request.getSlotDate())) {
            throw new IllegalArgumentException("Seçilen çalışan bu tarihte izinli görünüyor.");
        }

        boolean isOverlapping = timeSlotRepository.existsOverlappingSlot(
                barberId, request.getSlotDate(), request.getStartTime(), request.getEndTime());
        if (isOverlapping) {
            throw new IllegalArgumentException(
                    "Bu çalışan için belirtilen saat aralığında çakışan bir slot bulunuyor.");
        }

        Optional<TimeSlot> existingInactiveOpt = timeSlotRepository.findByBarberIdAndSlotDateAndStartTime(
                barberId, request.getSlotDate(), request.getStartTime());
        if (existingInactiveOpt.isPresent()) {
            TimeSlot reusable = existingInactiveOpt.get();
            if (!reusable.isActive() && !reusable.isBooked()) {
                reusable.setEndTime(request.getEndTime());
                reusable.setActive(true);
                return TimeSlotResponse.from(timeSlotRepository.save(reusable));
            }
            throw new IllegalArgumentException(
                    "Bu çalışan için belirtilen saat aralığında çakışan bir slot bulunuyor.");
        }

        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        TimeSlot slot = TimeSlot.builder()
                .shop(shop)
                .barber(barber)
                .slotDate(request.getSlotDate())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .booked(false)
                .active(true)
                .build();

        return TimeSlotResponse.from(timeSlotRepository.save(slot));
    }

    @Transactional
    public List<TimeSlotResponse> generateSlots(
            Long shopId, Long barberId, LocalDate date, LocalTime start, LocalTime end, int duration) {
        if (duration < 5 || duration > 480) {
            throw new IllegalArgumentException("Slot süresi 5 ile 480 dakika arasında olmalıdır.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Bitiş saati, başlangıç saatinden sonra olmalıdır.");
        }
        if (LocalDateTime.of(date, start)
                .isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate slot oluşturulamaz.");
        }

        Barber barber = barberRepository.findByIdAndShopIdAndDeletedFalseForUpdate(barberId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Çalışan bulunamadı."));

        if (!barber.isActive()) {
            throw new IllegalArgumentException("Pasif çalışan için slot oluşturulamaz.");
        }
        if (barber.isOnLeaveOn(date)) {
            throw new IllegalArgumentException("Seçilen çalışan bu tarihte izinli görünüyor.");
        }

        boolean isOverlapping = timeSlotRepository.existsOverlappingSlot(barberId, date, start, end);
        if (isOverlapping) {
            throw new IllegalArgumentException(
                    "Bu çalışan için belirtilen saat aralığında çakışan bir slot bulunuyor. Lütfen önce mevcut slotları temizleyin.");
        }

        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        Map<LocalTime, TimeSlot> existingByStartTime = new HashMap<>();
        for (TimeSlot existing : timeSlotRepository.findByBarberIdAndSlotDate(barberId, date)) {
            existingByStartTime.put(existing.getStartTime(), existing);
        }

        List<TimeSlot> slots = new ArrayList<>();
        LocalDateTime current = LocalDateTime.of(date, start);
        LocalDateTime endDateTime = LocalDateTime.of(date, end);

        while (!current.plusMinutes(duration)
                .isAfter(endDateTime)) {
            LocalDateTime slotEnd = current.plusMinutes(duration);
            LocalTime slotStartTime = current.toLocalTime();
            LocalTime slotEndTime = slotEnd.toLocalTime();

            TimeSlot reusable = existingByStartTime.get(slotStartTime);
            if (reusable != null) {
                if (!reusable.isActive() && !reusable.isBooked()) {
                    reusable.setEndTime(slotEndTime);
                    reusable.setActive(true);
                    slots.add(reusable);
                    current = slotEnd;
                    continue;
                }
                throw new IllegalArgumentException(
                        "Bu çalışan için belirtilen saat aralığında çakışan bir slot bulunuyor. Lütfen önce mevcut slotları temizleyin.");
            }

            TimeSlot slot = new TimeSlot();
            slot.setShop(shop);
            slot.setBarber(barber);
            slot.setSlotDate(date);
            slot.setStartTime(slotStartTime);
            slot.setEndTime(slotEndTime);
            slot.setActive(true);
            slot.setBooked(false);

            slots.add(slot);
            current = slotEnd;
        }

        if (slots.isEmpty()) {
            throw new IllegalArgumentException("Belirtilen saat aralığı seçilen slot süresi için yeterli değil.");
        }

        return timeSlotRepository.saveAll(slots)
                .stream()
                .map(TimeSlotResponse::from)
                .toList();
    }

    // Tüm aktif çalışanlar için kendi varsayılan saatlerine göre startDate..endDate arasında otomatik slot üretimi
    @Transactional
    public int generateSlotsForAllActiveBarbers(Long shopId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || startDate.isBefore(LocalDate.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Başlangıç tarihi bugünden önce olamaz.");
        }
        if (endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }

        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (totalDays > 31) {
            throw new IllegalArgumentException("Tek seferde en fazla 31 günlük slot üretilebilir.");
        }

        Shop shop = shopRepository.findByIdForUpdate(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        List<Barber> activeBarbers = barberRepository
                .findByShopIdAndActiveTrueAndDeletedFalseOrderByIdAsc(shopId);
        if (activeBarbers.isEmpty()) {
            throw new IllegalArgumentException("Slot üretilecek aktif çalışan bulunamadı.");
        }

        // Tüm tarih aralığındaki mevcut slotları (aktif + pasif) TEK sorguda çek ve bellekte grupla
        List<TimeSlot> existingSlots = timeSlotRepository
                .findByShopIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(shopId, startDate, endDate);

        Map<Long, Map<LocalDate, List<TimeSlot>>> existingByBarberAndDate = new HashMap<>();
        Map<Long, Map<LocalDate, Map<LocalTime, TimeSlot>>> existingByBarberDateStart = new HashMap<>();
        for (TimeSlot existing : existingSlots) {
            Long existingBarberId = existing.getBarber().getId();
            LocalDate slotDate = existing.getSlotDate();
            existingByBarberAndDate
                    .computeIfAbsent(existingBarberId, k -> new HashMap<>())
                    .computeIfAbsent(slotDate, k -> new ArrayList<>())
                    .add(existing);
            existingByBarberDateStart
                    .computeIfAbsent(existingBarberId, k -> new HashMap<>())
                    .computeIfAbsent(slotDate, k -> new HashMap<>())
                    .put(existing.getStartTime(), existing);
        }

        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        List<TimeSlot> toSave = new ArrayList<>();

        for (int i = 0; i < totalDays; i++) {
            LocalDate date = startDate.plusDays(i);

            for (Barber barber : activeBarbers) {
                if (barber.isOnLeaveOn(date)) {
                    continue;
                }

                LocalTime start = barber.getDefaultStartTime();
                LocalTime end = barber.getDefaultEndTime();
                Integer durationObj = barber.getDefaultSlotDuration();
                int duration = (durationObj != null) ? durationObj : 0;
                if (start == null || end == null || !end.isAfter(start) || duration <= 0) {
                    continue;
                }

                List<TimeSlot> daySlots = existingByBarberAndDate
                        .getOrDefault(barber.getId(), Collections.emptyMap())
                        .getOrDefault(date, Collections.emptyList());
                Map<LocalTime, TimeSlot> daySlotsByStart = existingByBarberDateStart
                        .getOrDefault(barber.getId(), Collections.emptyMap())
                        .getOrDefault(date, Collections.emptyMap());

                LocalDateTime current = LocalDateTime.of(date, start);
                LocalDateTime endDateTime = LocalDateTime.of(date, end);

                while (!current.plusMinutes(duration)
                        .isAfter(endDateTime)) {
                    LocalDateTime slotEnd = current.plusMinutes(duration);
                    LocalTime slotStartTime = current.toLocalTime();
                    LocalTime slotEndTime = slotEnd.toLocalTime();

                    boolean overlaps = daySlots.stream()
                            .filter(TimeSlot::isActive)
                            .anyMatch(
                                    existing -> existing.getStartTime()
                                            .isBefore(slotEndTime)
                                            && existing.getEndTime()
                                            .isAfter(slotStartTime)
                            );

                    if (!current.isBefore(now) && !overlaps) {
                        TimeSlot reusable = daySlotsByStart.get(slotStartTime);
                        if (reusable != null) {
                            if (!reusable.isActive() && !reusable.isBooked()) {
                                reusable.setEndTime(slotEndTime);
                                reusable.setActive(true);
                                toSave.add(reusable);
                            }
                        } else {
                            toSave.add(TimeSlot.builder()
                                    .shop(shop)
                                    .barber(barber)
                                    .slotDate(date)
                                    .startTime(slotStartTime)
                                    .endTime(slotEndTime)
                                    .active(true)
                                    .booked(false)
                                    .build());
                        }
                    }

                    current = slotEnd;
                }
            }
        }

        if (!toSave.isEmpty()) {
            timeSlotRepository.saveAll(toSave);
        }
        return toSave.size();
    }

    @Transactional
    public void deleteSlot(Long slotId, Long shopId) {
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot bulunamadı!"));

        if (!slot.getShop()
                .getId()
                .equals(shopId)) {
            throw new ForbiddenOperationException("Bu slot belirtilen dükkana ait değil!");
        }

        if (slot.isBooked()) {
            throw new IllegalStateException("Dolu olan bir slot silinemez! Önce randevuyu iptal etmelisiniz.");
        }

        if (appointmentRepository.existsByTimeSlotId(slotId)) {
            slot.setActive(false);
            timeSlotRepository.save(slot);
            return;
        }

        timeSlotRepository.delete(slot);
    }

    @Transactional
    public void deleteEmptySlotsByDate(Long shopId, LocalDate date, Long barberId) {
        if (barberId != null) {
            barberRepository.findByIdAndShopIdAndDeletedFalse(barberId, shopId)
                    .orElseThrow(() -> new ResourceNotFoundException("Çalışan bulunamadı."));
            timeSlotRepository.deleteUnbookedSlotsByBarberAndDate(barberId, date);
            timeSlotRepository.deactivateUnbookedSlotsWithAppointmentsByBarberAndDate(barberId, date);
            return;
        }
        timeSlotRepository.deleteUnbookedSlotsByShopAndDate(shopId, date);
        timeSlotRepository.deactivateUnbookedSlotsWithAppointmentsByShopAndDate(shopId, date);
    }
}