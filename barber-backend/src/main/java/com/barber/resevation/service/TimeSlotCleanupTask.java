package com.barber.resevation.service;

import com.barber.resevation.repository.TimeSlotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class TimeSlotCleanupTask {

    private final TimeSlotRepository timeSlotRepository;

    @Scheduled(cron = "0 0 3 * * ?", zone = "Europe/Istanbul")
    public void cleanUpPastUnbookedSlots() {
        log.info("Geçmiş tarihli boş randevu slotlarını temizleme işlemi başlatıldı...");

        LocalDate today = LocalDate.now(ZoneId.of("Europe/Istanbul"));
        int deletedCount = timeSlotRepository.deletePastUnbookedSlots(today);

        log.info("Temizleme tamamlandı. Toplam silinen geçmiş boş slot sayısı: {}", deletedCount);
    }
}