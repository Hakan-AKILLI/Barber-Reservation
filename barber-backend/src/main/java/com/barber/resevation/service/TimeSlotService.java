package com.barber.resevation.service;

import com.barber.resevation.dto.CreateTimeSlotRequest;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.entity.TimeSlot;
import com.barber.resevation.exception.ForbiddenOperationException;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.ShopRepository;
import com.barber.resevation.repository.TimeSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TimeSlotService {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");

    private final TimeSlotRepository timeSlotRepository;
    private final ShopRepository shopRepository;

    @Transactional(readOnly = true)
    public List<TimeSlot> getAvailableSlots(Long shopId, LocalDate date) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        if (!shop.isActive()) {
            return Collections.emptyList();
        }

        return timeSlotRepository.findByShopIdAndSlotDateAndActiveTrueAndBookedFalseOrderByStartTimeAsc(shopId, date);
    }

    @Transactional(readOnly = true)
    public List<TimeSlot> getSlotsForAdmin(Long shopId, LocalDate startDate, LocalDate endDate) {
        return timeSlotRepository.findByShopIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(shopId, startDate, endDate);
    }

    @Transactional
    public TimeSlot createSlot(Long shopId, CreateTimeSlotRequest request) {
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new IllegalArgumentException("Bitiş saati, başlangıç saatinden sonra olmalıdır.");
        }

        if (LocalDateTime.of(request.getSlotDate(), request.getStartTime()).isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate slot oluşturulamaz.");
        }

        boolean isOverlapping = timeSlotRepository.existsOverlappingSlot(
                shopId,
                request.getSlotDate(),
                request.getStartTime(),
                request.getEndTime()
        );

        if (isOverlapping) {
            throw new IllegalArgumentException("Bu saat aralığında önceden oluşturulmuş veya çakışan bir slot bulunuyor. Lütfen önce mevcut slotları temizleyin.");
        }

        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        TimeSlot slot = TimeSlot.builder()
                .shop(shop)
                .slotDate(request.getSlotDate())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .booked(false)
                .active(true)
                .build();

        return timeSlotRepository.save(slot);
    }

    @Transactional
    public List<TimeSlot> generateSlots(Long shopId, LocalDate date, LocalTime start, LocalTime end, int duration) {
        if (duration <= 0) {
            throw new IllegalArgumentException("Slot süresi 0'dan büyük olmalıdır.");
        }
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Bitiş saati, başlangıç saatinden sonra olmalıdır.");
        }
        if (LocalDateTime.of(date, start).isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate slot oluşturulamaz.");
        }

        boolean isOverlapping = timeSlotRepository.existsOverlappingSlot(shopId, date, start, end);
        if (isOverlapping) {
            throw new IllegalArgumentException("Bu saat aralığında önceden oluşturulmuş veya çakışan bir slot bulunuyor. Lütfen önce mevcut slotları temizleyin.");
        }

        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        List<TimeSlot> slots = new ArrayList<>();
        LocalDateTime current = LocalDateTime.of(date, start);
        LocalDateTime endDateTime = LocalDateTime.of(date, end);

        while (!current.plusMinutes(duration).isAfter(endDateTime)) {
            LocalDateTime slotEnd = current.plusMinutes(duration);

            TimeSlot slot = new TimeSlot();
            slot.setShop(shop);
            slot.setSlotDate(date);
            slot.setStartTime(current.toLocalTime());
            slot.setEndTime(slotEnd.toLocalTime());
            slot.setActive(true);
            slot.setBooked(false);

            slots.add(slot);
            current = slotEnd;
        }

        if (slots.isEmpty()) {
            throw new IllegalArgumentException("Belirtilen saat aralığı seçilen slot süresi için yeterli değil.");
        }

        return timeSlotRepository.saveAll(slots);
    }

    @Transactional
    public void deleteSlot(Long slotId, Long shopId) {
        TimeSlot slot = timeSlotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Slot bulunamadı!"));

        if (!slot.getShop().getId().equals(shopId)) {
            throw new ForbiddenOperationException("Bu slot belirtilen dükkana ait değil!");
        }

        if (slot.isBooked()) {
            throw new IllegalStateException("Dolu olan bir slot silinemez! Önce randevuyu iptal etmelisiniz.");
        }

        timeSlotRepository.delete(slot);
    }

    @Transactional
    public void deleteEmptySlotsByDate(Long shopId, LocalDate date) {
        timeSlotRepository.deleteUnbookedSlotsByShopAndDate(shopId, date);
    }
}