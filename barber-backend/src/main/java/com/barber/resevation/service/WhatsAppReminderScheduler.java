package com.barber.resevation.service;

import com.barber.resevation.entity.Appointment;
import com.barber.resevation.repository.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WhatsAppReminderScheduler {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");

    private final AppointmentRepository appointmentRepository;
    private final WhatsAppNotificationService whatsAppNotificationService;

    // Her gün saat 19:00'da yarınki randevulara hatırlatma atar
    @Scheduled(cron = "0 0 19 * * *", zone = "Europe/Istanbul")
    @Transactional
    public void sendOneDayBeforeReminders() {
        LocalDate tomorrow = LocalDate.now(SHOP_ZONE).plusDays(1);
        List<Appointment> appointments = appointmentRepository.findAppointmentsForTomorrow(tomorrow);

        for (Appointment app : appointments) {
            whatsAppNotificationService.sendReminderMessage(
                    app.getCustomerPhone(),
                    "Merhaba " + app.getCustomerName() + ", yarın saat "
                            + app.getTimeSlot().getStartTime() + " için randevunuz bulunmaktadır."
            );
            app.setReminder1DaySent(true);
        }
        appointmentRepository.saveAll(appointments);
    }

    // Her 5 dakikada bir 2 saat kalan randevuları bulur
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void sendTwoHoursBeforeReminders() {
        LocalDateTime targetStart = LocalDateTime.now(SHOP_ZONE).plusHours(2);
        LocalDateTime targetEnd = targetStart.plusMinutes(5);

        if (!targetStart.toLocalDate().equals(targetEnd.toLocalDate())) {
            return;
        }

        List<Appointment> appointments = appointmentRepository.findAppointmentsInTimeRangeFor2Hours(
                targetStart.toLocalDate(),
                targetStart.toLocalTime(),
                targetEnd.toLocalTime()
        );

        for (Appointment app : appointments) {
            whatsAppNotificationService.sendReminderMessage(
                    app.getCustomerPhone(),
                    "Hatırlatma: Randevunuza 2 saat kaldı. (" + app.getTimeSlot().getStartTime() + ")"
            );
            app.setReminder2HoursSent(true);
        }
        appointmentRepository.saveAll(appointments);
    }

    // Her 5 dakikada bir 30 dakika kalan randevuları bulur
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void sendThirtyMinsBeforeReminders() {
        LocalDateTime targetStart = LocalDateTime.now(SHOP_ZONE).plusMinutes(30);
        LocalDateTime targetEnd = targetStart.plusMinutes(5);

        if (!targetStart.toLocalDate().equals(targetEnd.toLocalDate())) {
            return;
        }

        List<Appointment> appointments = appointmentRepository.findAppointmentsInTimeRangeFor30Mins(
                targetStart.toLocalDate(),
                targetStart.toLocalTime(),
                targetEnd.toLocalTime()
        );

        for (Appointment app : appointments) {
            whatsAppNotificationService.sendReminderMessage(
                    app.getCustomerPhone(),
                    "Hatırlatma: Randevunuza yarım saat kaldı. (" + app.getTimeSlot().getStartTime() + ")"
            );
            app.setReminder30MinSent(true);
        }
        appointmentRepository.saveAll(appointments);
    }
}