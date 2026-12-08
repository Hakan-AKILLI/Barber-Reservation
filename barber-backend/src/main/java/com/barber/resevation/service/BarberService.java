package com.barber.resevation.service;

import com.barber.resevation.dto.request.BarberRequest;
import com.barber.resevation.dto.response.BarberResponse;
import com.barber.resevation.dto.response.PublicBarberResponse;
import com.barber.resevation.dto.request.BarberScheduleLeaveRequest;
import com.barber.resevation.entity.Appointment;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.entity.TimeSlot;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AppointmentRepository;
import com.barber.resevation.repository.BarberRepository;
import com.barber.resevation.repository.ShopRepository;
import com.barber.resevation.repository.TimeSlotRepository;
import com.barber.resevation.util.PhoneNumberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BarberService {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");

    private final BarberRepository barberRepository;
    private final ShopRepository shopRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final WhatsAppNotificationService whatsAppNotificationService;

    @Transactional(readOnly = true)
    public List<BarberResponse> getBarbersForAdmin(Long shopId) {
        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();

        Map<Long, Integer> futureCountsByBarber = new HashMap<>();
        for (Object[] row : appointmentRepository.countFutureConfirmedAppointmentsByShopGroupedByBarber(
                shopId, today, now.toLocalTime())) {
            Long barberId = ((Number) row[0]).longValue();
            int count = ((Number) row[1]).intValue();
            futureCountsByBarber.put(barberId, count);
        }

        return barberRepository.findByShopIdAndDeletedFalseOrderByIdAsc(shopId)
                .stream()
                .map(b -> toResponse(b, today, futureCountsByBarber.getOrDefault(b.getId(), 0)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicBarberResponse> getActiveBarbersForCustomer(Long shopId) {
        LocalDate today = LocalDate.now(SHOP_ZONE);
        return barberRepository.findByShopIdAndActiveTrueAndDeletedFalseOrderByIdAsc(shopId)
                .stream()
                .map(b -> toPublicResponse(b, today))
                .toList();
    }

    @Transactional
    public BarberResponse createBarber(Long shopId, BarberRequest request) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        LocalTime startTime = request.getDefaultStartTime() != null
                ? request.getDefaultStartTime() : LocalTime.of(10, 0);
        LocalTime endTime = request.getDefaultEndTime() != null
                ? request.getDefaultEndTime() : LocalTime.of(20, 0);
        Integer duration = request.getDefaultSlotDuration() != null
                ? request.getDefaultSlotDuration() : 45;

        validateSchedule(startTime, endTime, duration);

        Barber barber = Barber.builder()
                .shop(shop)
                .name(request.getName()
                        .trim())
                .phone(normalizeOptionalPhone(request.getPhone()))
                .specialty(normalizeOptional(request.getSpecialty()))
                .defaultStartTime(startTime)
                .defaultEndTime(endTime)
                .defaultSlotDuration(duration)
                .dayOff(request.getDayOff())
                .active(true)
                .deleted(false)
                .build();

        return toResponse(barberRepository.save(barber));
    }

    @Transactional
    public BarberResponse updateBarber(Long shopId, Long barberId, BarberRequest request) {
        Barber barber = findBarberForShop(shopId, barberId);

        barber.setName(request.getName()
                .trim());
        barber.setPhone(normalizeOptionalPhone(request.getPhone()));
        barber.setSpecialty(normalizeOptional(request.getSpecialty()));

        if (request.getDefaultStartTime() != null && request.getDefaultEndTime() != null) {
            Integer duration = request.getDefaultSlotDuration() != null
                    ? request.getDefaultSlotDuration() : barber.getDefaultSlotDuration();
            validateSchedule(request.getDefaultStartTime(), request.getDefaultEndTime(), duration);
            barber.setDefaultStartTime(request.getDefaultStartTime());
            barber.setDefaultEndTime(request.getDefaultEndTime());
            barber.setDefaultSlotDuration(duration);
        }
        if (request.getDayOff() != null) {
            barber.setDayOff(request.getDayOff());
        }

        return toResponse(barberRepository.save(barber));
    }

    @Transactional
    public BarberResponse updateBarberStatus(Long shopId, Long barberId, boolean active) {
        Barber barber = findBarberForShop(shopId, barberId);
        barber.setActive(active);
        return toResponse(barberRepository.save(barber));
    }

    @Transactional
    public BarberResponse updateScheduleAndLeave(Long shopId, Long barberId, BarberScheduleLeaveRequest request) {
        Barber barber = findBarberForShop(shopId, barberId);

        LocalTime startTime = request.getDefaultStartTime() != null
                ? request.getDefaultStartTime() : barber.getDefaultStartTime();
        LocalTime endTime = request.getDefaultEndTime() != null
                ? request.getDefaultEndTime() : barber.getDefaultEndTime();
        Integer duration = request.getDefaultSlotDuration() != null
                ? request.getDefaultSlotDuration() : barber.getDefaultSlotDuration();

        validateSchedule(startTime, endTime, duration);

        barber.setDefaultStartTime(startTime);
        barber.setDefaultEndTime(endTime);
        barber.setDefaultSlotDuration(duration);
        barber.setDayOff(request.getDayOff());

        // İzin tarihleri kontrolü (ikisi de null ise izin kaldırılır)
        LocalDate leaveStart = request.getLeaveStartDate();
        LocalDate leaveEnd = request.getLeaveEndDate();

        if ((leaveStart != null && leaveEnd == null) || (leaveStart == null && leaveEnd != null)) {
            throw new IllegalArgumentException("İzin başlangıç ve bitiş tarihlerinin ikisi birlikte girilmelidir.");
        }

        if (leaveStart != null && leaveEnd != null && leaveEnd.isBefore(leaveStart)) {
            throw new IllegalArgumentException("İzin bitiş tarihi başlangıç tarihinden önce olamaz.");
        }

        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();

        Map<Long, Appointment> conflictsById = new LinkedHashMap<>();
        if (leaveStart != null && leaveEnd != null) {
            for (Appointment app : appointmentRepository.findConfirmedAppointmentsByBarberAndDateRange(
                    barberId, leaveStart, leaveEnd, today, now.toLocalTime())) {
                conflictsById.put(app.getId(), app);
            }
        }
        if (request.getDayOff() != null) {
            for (Appointment app : appointmentRepository.findFutureConfirmedAppointmentsByBarber(
                    barberId, today, now.toLocalTime())) {
                if (app.getTimeSlot().getSlotDate().getDayOfWeek() == request.getDayOff()) {
                    conflictsById.put(app.getId(), app);
                }
            }
        }

        if (!conflictsById.isEmpty() && !request.isCancelConflictingAppointments()) {
            throw new IllegalStateException(
                    "Bu izin veya haftalık izin günü değişikliğinde " + conflictsById.size()
                            + " adet aktif randevu bulunuyor. Onaylarsanız bu randevular iptal edilecektir."
            );
        }

        // Onaylandıysa çakışan randevuları iptal et
        for (Appointment app : conflictsById.values()) {
            app.setStatus("CANCELLED");
            TimeSlot slot = app.getTimeSlot();
            slot.setBooked(false);
            timeSlotRepository.save(slot);
            appointmentRepository.save(app);
            whatsAppNotificationService.sendAppointmentCancellation(app.getCustomerPhone());
        }

        // Tarih aralıklı izindeki ileri tarihli boş slotları temizle / pasife al
        if (leaveStart != null && leaveEnd != null) {
            LocalDate effectiveLeaveStart = leaveStart.isBefore(today) ? today : leaveStart;
            if (!leaveEnd.isBefore(effectiveLeaveStart)) {
                timeSlotRepository.deleteUnbookedSlotsByBarberAndDateRange(barberId, effectiveLeaveStart, leaveEnd);
                timeSlotRepository.deactivateUnbookedSlotsWithAppointmentsByBarberAndDateRange(
                        barberId, effectiveLeaveStart, leaveEnd);
            }
        }

        // Haftalık izin günündeki ileri tarihli boş slotları temizle / pasife al
        if (request.getDayOff() != null) {
            List<TimeSlot> futureUnbookedSlots = timeSlotRepository
                    .findByBarberIdAndSlotDateGreaterThanEqualAndBookedFalseAndActiveTrue(barberId, today);
            List<TimeSlot> dayOffSlots = futureUnbookedSlots.stream()
                    .filter(slot -> slot.getSlotDate().getDayOfWeek() == request.getDayOff())
                    .toList();

            if (!dayOffSlots.isEmpty()) {
                Set<Long> slotsWithAppointments = appointmentRepository.findTimeSlotIdsWithAppointments(
                        dayOffSlots.stream().map(TimeSlot::getId).toList());
                List<TimeSlot> toDeactivate = new ArrayList<>();
                List<TimeSlot> toDelete = new ArrayList<>();

                for (TimeSlot slot : dayOffSlots) {
                    if (slotsWithAppointments.contains(slot.getId())) {
                        slot.setActive(false);
                        toDeactivate.add(slot);
                    } else {
                        toDelete.add(slot);
                    }
                }

                if (!toDeactivate.isEmpty()) {
                    timeSlotRepository.saveAll(toDeactivate);
                }
                if (!toDelete.isEmpty()) {
                    timeSlotRepository.deleteAll(toDelete);
                }
            }
        }

        barber.setLeaveStartDate(leaveStart);
        barber.setLeaveEndDate(leaveEnd);

        return toResponse(barberRepository.save(barber));
    }

    @Transactional
    public int deleteBarber(Long shopId, Long barberId) {
        Barber barber = findBarberForShop(shopId, barberId);

        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();
        LocalTime nowTime = now.toLocalTime();

        // 1. İleri tarihli tüm aktif randevuları iptal et ve müşterilere haber ver
        List<Appointment> futureAppointments = appointmentRepository
                .findFutureConfirmedAppointmentsByBarber(barberId, today, nowTime);

        for (Appointment app : futureAppointments) {
            app.setStatus("CANCELLED");
            TimeSlot slot = app.getTimeSlot();
            slot.setBooked(false);
            timeSlotRepository.save(slot);
            appointmentRepository.save(app);
            whatsAppNotificationService.sendAppointmentCancellation(app.getCustomerPhone());
        }

        // 2. İleri tarihli boş slotları temizle / pasife al
        timeSlotRepository.deleteFutureUnbookedSlotsByBarber(barberId, today);
        timeSlotRepository.deactivateFutureUnbookedSlotsWithAppointmentsByBarber(barberId, today);

        // 3. Soft delete (geçmiş randevuların FK bütünlüğü korunur)
        barber.setActive(false);
        barber.setDeleted(true);
        barberRepository.save(barber);

        return futureAppointments.size();
    }

    private Barber findBarberForShop(Long shopId, Long barberId) {
        return barberRepository.findByIdAndShopIdAndDeletedFalse(barberId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Çalışan bulunamadı."));
    }

    private void validateSchedule(LocalTime startTime, LocalTime endTime, Integer duration) {
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Varsayılan bitiş saati başlangıç saatinden sonra olmalıdır.");
        }
        if (duration == null || duration < 5 || duration > 480) {
            throw new IllegalArgumentException("Varsayılan slot süresi 5 ile 480 dakika arasında olmalıdır.");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.trim()
                .isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeOptionalPhone(String value) {
        String trimmed = normalizeOptional(value);
        return trimmed == null ? null : PhoneNumberUtil.normalizeTurkishMobile(trimmed);
    }

    private BarberResponse toResponse(Barber barber) {
        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();
        int futureCount = (int) appointmentRepository.countFutureConfirmedAppointmentsByBarber(
                barber.getId(), today, now.toLocalTime());
        return toResponse(barber, today, futureCount);
    }

    private BarberResponse toResponse(Barber barber, LocalDate today, int futureCount) {
        return BarberResponse.builder()
                .id(barber.getId())
                .name(barber.getName())
                .phone(barber.getPhone())
                .specialty(barber.getSpecialty())
                .defaultStartTime(barber.getDefaultStartTime())
                .defaultEndTime(barber.getDefaultEndTime())
                .defaultSlotDuration(barber.getDefaultSlotDuration())
                .dayOff(barber.getDayOff())
                .leaveStartDate(barber.getLeaveStartDate())
                .leaveEndDate(barber.getLeaveEndDate())
                .active(barber.isActive())
                .onLeaveToday(barber.isActive() && barber.isOnLeaveOn(today))
                .futureActiveAppointments(futureCount)
                .build();
    }

    private PublicBarberResponse toPublicResponse(Barber barber, LocalDate today) {
        return PublicBarberResponse.builder()
                .id(barber.getId())
                .name(barber.getName())
                .specialty(barber.getSpecialty())
                .dayOff(barber.getDayOff())
                .leaveStartDate(barber.getLeaveStartDate())
                .leaveEndDate(barber.getLeaveEndDate())
                .active(barber.isActive())
                .onLeaveToday(barber.isActive() && barber.isOnLeaveOn(today))
                .build();
    }
}