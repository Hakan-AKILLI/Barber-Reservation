package com.barber.resevation.service;

import com.barber.resevation.dto.request.BarberRequest;
import com.barber.resevation.dto.response.BarberResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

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
        return barberRepository.findByShopIdAndDeletedFalseOrderByIdAsc(shopId)
                .stream()
                .map(b -> toResponse(b, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BarberResponse> getActiveBarbersForCustomer(Long shopId) {
        return barberRepository.findByShopIdAndActiveTrueAndDeletedFalseOrderByIdAsc(shopId)
                .stream()
                .map(b -> toResponse(b, false))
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
                .phone(normalizeOptional(request.getPhone()))
                .specialty(normalizeOptional(request.getSpecialty()))
                .defaultStartTime(startTime)
                .defaultEndTime(endTime)
                .defaultSlotDuration(duration)
                .dayOff(request.getDayOff())
                .active(true)
                .deleted(false)
                .build();

        return toResponse(barberRepository.save(barber), true);
    }

    @Transactional
    public BarberResponse updateBarber(Long shopId, Long barberId, BarberRequest request) {
        Barber barber = findBarberForShop(shopId, barberId);

        barber.setName(request.getName()
                .trim());
        barber.setPhone(normalizeOptional(request.getPhone()));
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

        return toResponse(barberRepository.save(barber), true);
    }

    @Transactional
    public BarberResponse updateBarberStatus(Long shopId, Long barberId, boolean active) {
        Barber barber = findBarberForShop(shopId, barberId);
        barber.setActive(active);
        return toResponse(barberRepository.save(barber), true);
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

        if (leaveStart != null && leaveEnd != null) {
            if (leaveEnd.isBefore(leaveStart)) {
                throw new IllegalArgumentException("İzin bitiş tarihi başlangıç tarihinden önce olamaz.");
            }

            List<Appointment> conflicts = appointmentRepository
                    .findConfirmedAppointmentsByBarberAndDateRange(barberId, leaveStart, leaveEnd);

            if (!conflicts.isEmpty() && !request.isCancelConflictingAppointments()) {
                throw new IllegalStateException(
                        "Bu izin tarih aralığında " + conflicts.size()
                                + " adet aktif randevu bulunuyor. Onaylarsanız bu randevular iptal edilecektir."
                );
            }

            // Onaylandıysa çakışan randevuları iptal et
            for (Appointment app : conflicts) {
                app.setStatus("CANCELLED");
                TimeSlot slot = app.getTimeSlot();
                slot.setBooked(false);
                timeSlotRepository.save(slot);
                appointmentRepository.save(app);
                whatsAppNotificationService.sendAppointmentCancellation(app.getCustomerPhone());
            }

            // İzin aralığındaki boş slotları temizle
            timeSlotRepository.deleteUnbookedSlotsByBarberAndDateRange(barberId, leaveStart, leaveEnd);
        }

        barber.setLeaveStartDate(leaveStart);
        barber.setLeaveEndDate(leaveEnd);

        return toResponse(barberRepository.save(barber), true);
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

        // 2. İleri tarihli boş slotları temizle
        timeSlotRepository.deleteFutureUnbookedSlotsByBarber(barberId, today);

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
        if (duration == null || duration <= 0) {
            throw new IllegalArgumentException("Varsayılan slot süresi 0'dan büyük olmalıdır.");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null || value.trim()
                .isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private BarberResponse toResponse(Barber barber, boolean includeCounts) {
        LocalDateTime now = LocalDateTime.now(SHOP_ZONE);
        LocalDate today = now.toLocalDate();
        int futureCount = includeCounts
                ? appointmentRepository.findFutureConfirmedAppointmentsByBarber(
                        barber.getId(), today, now.toLocalTime())
                .size()
                : 0;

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
}