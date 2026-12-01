package com.barber.resevation.service;

import com.barber.resevation.dto.AppointmentBookingRequest;
import com.barber.resevation.entity.Appointment;
import com.barber.resevation.entity.TimeSlot;
import com.barber.resevation.exception.ForbiddenOperationException;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AppointmentRepository;
import com.barber.resevation.repository.BlacklistRepository;
import com.barber.resevation.repository.TimeSlotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
    public Appointment bookAppointment(AppointmentBookingRequest request) {
        // 1. Slotu pessimistic lock ile bul (çifte rezervasyonu önler)
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(request.getTimeSlotId())
                .orElseThrow(() -> new ResourceNotFoundException("Seçilen saat dilimi bulunamadı."));

        // 2. Dükkan açık mı kontrol et
        if (!slot.getShop().isActive()) {
            throw new IllegalStateException("Bu dükkan şu an online randevu alımına kapalıdır.");
        }

        // 3. Geçmiş tarih/saat kontrolü
        LocalDateTime slotDateTime = LocalDateTime.of(slot.getSlotDate(), slot.getStartTime());
        if (slotDateTime.isBefore(LocalDateTime.now(SHOP_ZONE))) {
            throw new IllegalArgumentException("Geçmiş tarih veya saate randevu alınamaz.");
        }

        // 4. Kara liste kontrolü
        boolean isBanned = blacklistRepository.existsByShopIdAndCustomerPhone(
                slot.getShop().getId(),
                request.getCustomerPhone().trim()
        );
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
                .customerName(request.getCustomerName().trim())
                .customerPhone(request.getCustomerPhone().trim())
                .serviceType(request.getServiceType().trim())
                .timeSlot(slot)
                .build();

        Appointment savedAppointment = appointmentRepository.save(appointment);

        // 7. WhatsApp onay mesajı
        whatsAppNotificationService.sendAppointmentConfirmation(savedAppointment.getCustomerPhone());

        return savedAppointment;
    }

    @Transactional
    public void cancelAppointment(String cancellationCode) {
        Appointment appointment = appointmentRepository.findByCancellationCode(cancellationCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Geçersiz iptal kodu."));

        if ("CANCELLED".equalsIgnoreCase(appointment.getStatus())) {
            throw new IllegalStateException("Bu randevu zaten iptal edilmiş.");
        }

        TimeSlot slot = appointment.getTimeSlot();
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
    public List<Appointment> getDailyAppointments(Long shopId, LocalDate date) {
        return appointmentRepository.findAppointmentsByShopAndDate(shopId, date);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsByDateRange(Long shopId, LocalDate startDate, LocalDate endDate) {
        return appointmentRepository.findAppointmentsByShopAndDateRange(shopId, startDate, endDate);
    }

    @Transactional
    public Appointment updateStatus(Long shopId, Long id, String newStatus) {
        String normalizedStatus = newStatus == null ? "" : newStatus.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Geçersiz randevu durumu: " + newStatus);
        }

        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Randevu bulunamadı."));

        if (!appointment.getShop().getId().equals(shopId)) {
            throw new ForbiddenOperationException("Bu randevu üzerinde işlem yapma yetkiniz bulunmuyor.");
        }

        if ("CANCELLED".equalsIgnoreCase(appointment.getStatus())) {
            throw new IllegalStateException("İptal edilmiş bir randevunun durumu değiştirilemez.");
        }

        appointment.setStatus(normalizedStatus);

        if ("CANCELLED".equals(normalizedStatus)) {
            TimeSlot slot = appointment.getTimeSlot();
            slot.setBooked(false);
            timeSlotRepository.save(slot);
        }

        return appointmentRepository.save(appointment);
    }
}