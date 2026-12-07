package com.barber.resevation.service;

import com.barber.resevation.dto.request.AppointmentBookingRequest;
import com.barber.resevation.dto.response.AppointmentResponse;
import com.barber.resevation.entity.Appointment;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.TimeSlot;
import com.barber.resevation.exception.ForbiddenOperationException;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AppointmentRepository;
import com.barber.resevation.repository.BlacklistRepository;
import com.barber.resevation.repository.TimeSlotRepository;
import com.barber.resevation.util.PhoneNumberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");
    private static final Set<String> VALID_STATUSES = Set.of("CONFIRMED", "CANCELLED");

    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final BlacklistRepository blacklistRepository;
    private final WhatsAppNotificationService whatsAppNotificationService;

    @Transactional
    public AppointmentResponse bookAppointment(AppointmentBookingRequest request) {
        // 1. Slotu pessimistic lock ile bul (çifte rezervasyonu önler)
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.getTimeSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Seçilen saat dilimi bulunamadı."));

        // 2. Dükkan ve çalışan kontrolü
        if (!slot.getShop().isActive()) {
            throw new IllegalStateException("Bu dükkan şu an online randevu alımına kapalıdır.");
        }

        Barber barber = slot.getBarber();
        if (barber.isDeleted() || !barber.isActive()) {
            throw new IllegalStateException("Seçilen çalışan şu an randevu alımına kapalıdır.");
        }
        if (barber.isOnLeaveOn(slot.getSlotDate())) {
            throw new IllegalStateException("Seçilen çalışan bu tarihte izinlidir.");
        }
        // 3. Geçmiş tarih/saat kontrolü
        LocalDateTime slotDateTime = LocalDateTime.of(slot.getSlotDate(), slot.getStartTime());
        if (slotDateTime.isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate randevu alınamaz.");
        }

        // 4. Telefonu normalize et ve kara liste kontrolü yap (05xx ve eski 5xx kayıtları dahil)
        String normalizedPhone = PhoneNumberUtil.normalizeTurkishMobile(request.getCustomerPhone());
        Long shopId = slot.getShop().getId();
        boolean isBanned = blacklistRepository.existsByShopIdAndCustomerPhone(shopId, normalizedPhone)
                || blacklistRepository.existsByShopIdAndCustomerPhone(shopId, normalizedPhone.substring(1));
        if (isBanned) {
            throw new IllegalArgumentException("Bu telefon numarası kara listede olduğu için randevu alamaz.");
        }

        // 5. Slot müsaitlik kontrolü
        if (!slot.isActive()) {
            throw new IllegalStateException("Bu saat dilimi berber tarafından kapatılmıştır.");
        }
        if (slot.isBooked()) {
            throw new IllegalStateException("Seçtiğiniz saat az önce rezerve edildi, lütfen başka bir saat seçin.");
        }

        // 6. Slotu kapat ve randevuyu kaydet
        slot.setBooked(true);
        timeSlotRepository.save(slot);

        Appointment appointment = Appointment.builder()
                .shop(slot.getShop())
                .barber(barber)
                .customerName(request.getCustomerName().trim())
                .customerPhone(normalizedPhone)
                .serviceType(request.getServiceType().trim())
                .timeSlot(slot)
                .build();

        Appointment savedAppointment = appointmentRepository.save(appointment);

        // 7. WhatsApp onay mesajı
        whatsAppNotificationService.sendAppointmentConfirmation(savedAppointment.getCustomerPhone());

        return AppointmentResponse.from(savedAppointment);
    }

    @Transactional
    public void cancelAppointment(String cancellationCode) {
        if (cancellationCode == null || cancellationCode.isBlank()) {
            throw new ResourceNotFoundException("Geçersiz iptal kodu.");
        }
        Appointment appointment = appointmentRepository.findByCancellationCodeIgnoreCaseForUpdate(cancellationCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Geçersiz iptal kodu."));

        if ("CANCELLED".equalsIgnoreCase(appointment.getStatus())) {
            throw new IllegalStateException("Bu randevu zaten iptal edilmiş.");
        }

        TimeSlot slot = timeSlotRepository.findByIdForUpdate(appointment.getTimeSlot().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Randevuya ait saat dilimi bulunamadı."));
        LocalDateTime slotDateTime = LocalDateTime.of(slot.getSlotDate(), slot.getStartTime());
        if (slotDateTime.isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalStateException("Saati geçmiş bir randevu iptal edilemez.");
        }

        appointment.setStatus("CANCELLED");
        slot.setBooked(false);
        timeSlotRepository.save(slot);
        appointmentRepository.save(appointment);

        whatsAppNotificationService.sendAppointmentCancellation(appointment.getCustomerPhone());
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getDailyAppointments(Long shopId, LocalDate date, Long barberId) {
        List<Appointment> appointments = (barberId != null)
                ? appointmentRepository.findAppointmentsByShopAndBarberAndDate(shopId, barberId, date)
                : appointmentRepository.findAppointmentsByShopAndDate(shopId, date);
        return appointments.stream()
                .map(AppointmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> getAppointmentsByDateRange(
            Long shopId, LocalDate startDate, LocalDate endDate, Long barberId) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > 93) {
            throw new IllegalArgumentException("Tek seferde en fazla 93 günlük randevu sorgulanabilir.");
        }
        List<Appointment> appointments = (barberId != null)
                ? appointmentRepository.findAppointmentsByShopAndBarberAndDateRange(
                        shopId, barberId, startDate, endDate)
                : appointmentRepository.findAppointmentsByShopAndDateRange(shopId, startDate, endDate);
        return appointments.stream()
                .map(AppointmentResponse::from)
                .toList();
    }

    @Transactional
    public AppointmentResponse updateStatus(Long shopId, Long id, String newStatus) {
        String normalizedStatus = newStatus == null ? "" : newStatus.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Geçersiz randevu durumu: " + newStatus);
        }

        Appointment appointment = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Randevu bulunamadı."));

        if (!appointment.getShop().getId().equals(shopId)) {
            throw new ForbiddenOperationException("Bu randevu üzerinde işlem yapma yetkiniz bulunmuyor.");
        }

        if ("CANCELLED".equalsIgnoreCase(appointment.getStatus())) {
            throw new IllegalStateException("İptal edilmiş bir randevunun durumu değiştirilemez.");
        }

        appointment.setStatus(normalizedStatus);

        if ("CANCELLED".equals(normalizedStatus)) {
            TimeSlot slot = timeSlotRepository.findByIdForUpdate(appointment.getTimeSlot().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Randevuya ait saat dilimi bulunamadı."));
            slot.setBooked(false);
            timeSlotRepository.save(slot);
        }

        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }
}