package com.barber.resevation.repository;

import com.barber.resevation.entity.Appointment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // Müşterinin kendi randevusunu iptal koduyla bulması (Kod zaten benzersiz olmalı)
    Optional<Appointment> findByCancellationCode(String cancellationCode);

    @EntityGraph(attributePaths = {"timeSlot", "barber"})
    Optional<Appointment> findByCancellationCodeIgnoreCase(String cancellationCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE LOWER(a.cancellationCode) = LOWER(:code)")
    Optional<Appointment> findByCancellationCodeIgnoreCaseForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Appointment a WHERE a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    boolean existsByTimeSlotId(Long timeSlotId);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber JOIN FETCH a.shop WHERE a.id = :id")
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    // YENİ: Belirli bir dükkanın tüm randevularını getir
    List<Appointment> findByShopId(Long shopId);

    // GÜNCELLENDİ: Admin için SEÇİLEN DÜKKANIN ve seçilen günün randevularını saate göre sıralı getirir
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.shop.id = :shopId AND a.timeSlot.slotDate = :date ORDER BY a.timeSlot.startTime ASC")
    List<Appointment> findAppointmentsByShopAndDate(@Param("shopId") Long shopId, @Param("date") LocalDate date);

    // --- SİSTEM GENELİ OTOMATİK HATIRLATICI (CRON) SORGULARI ---
    // (Bunlar tüm dükkanlardaki müşterileri tarayıp toplu hatırlatma atmak için aynı kalabilir)

    // Yarınki randevuları bul (1 Gün Öncesi için)
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.status = 'CONFIRMED' AND a.timeSlot.slotDate = :tomorrow AND a.reminder1DaySent = false")
    List<Appointment> findAppointmentsForTomorrow(@Param("tomorrow") LocalDate tomorrow);

    // Belirli bir saat aralığındaki randevuları bul (2 saat ve 30 dk öncesi için)
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.status = 'CONFIRMED' AND a.timeSlot.slotDate = :today " +
            "AND a.timeSlot.startTime >= :start AND a.timeSlot.startTime <= :end AND a.reminder2HoursSent = false")
    List<Appointment> findAppointmentsInTimeRangeFor2Hours(@Param("today") LocalDate today,
                                                           @Param("start") LocalTime start,
                                                           @Param("end") LocalTime end);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.status = 'CONFIRMED' AND a.timeSlot.slotDate = :today " +
            "AND a.timeSlot.startTime >= :start AND a.timeSlot.startTime <= :end AND a.reminder30MinSent = false")
    List<Appointment> findAppointmentsInTimeRangeFor30Mins(@Param("today") LocalDate today,
                                                           @Param("start") LocalTime start,
                                                           @Param("end") LocalTime end);

    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.shop.id = :shopId AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate ORDER BY a.timeSlot.slotDate ASC, a.timeSlot.startTime ASC")
    List<Appointment> findAppointmentsByShopAndDateRange(
            @Param("shopId") Long shopId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // Admin: belirli bir çalışanın günlük randevuları
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.shop.id = :shopId AND a.barber.id = :barberId AND a.timeSlot.slotDate = :date ORDER BY a.timeSlot.startTime ASC")
    List<Appointment> findAppointmentsByShopAndBarberAndDate(
            @Param("shopId") Long shopId,
            @Param("barberId") Long barberId,
            @Param("date") LocalDate date);

    // Admin: belirli bir çalışanın tarih aralığındaki randevuları (Takvim filtresi)
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot JOIN FETCH a.barber WHERE a.shop.id = :shopId AND a.barber.id = :barberId AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate ORDER BY a.timeSlot.slotDate ASC, a.timeSlot.startTime ASC")
    List<Appointment> findAppointmentsByShopAndBarberAndDateRange(
            @Param("shopId") Long shopId,
            @Param("barberId") Long barberId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // Çalışan işten ayrılınca / haftalık izin çakışmasında kullanılacak ileri tarihli aktif randevular
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot WHERE a.barber.id = :barberId AND a.status = 'CONFIRMED' AND (a.timeSlot.slotDate > :today OR (a.timeSlot.slotDate = :today AND a.timeSlot.startTime >= :nowTime))")
    List<Appointment> findFutureConfirmedAppointmentsByBarber(
            @Param("barberId") Long barberId,
            @Param("today") LocalDate today,
            @Param("nowTime") LocalTime nowTime);

    // İzin tarih aralığına denk gelen aktif randevular
    @Query("SELECT a FROM Appointment a JOIN FETCH a.timeSlot WHERE a.barber.id = :barberId AND a.status = 'CONFIRMED' AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate")
    List<Appointment> findConfirmedAppointmentsByBarberAndDateRange(
            @Param("barberId") Long barberId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT a.barber.id, COUNT(a) FROM Appointment a WHERE a.shop.id = :shopId AND a.status = 'CONFIRMED' AND (a.timeSlot.slotDate > :today OR (a.timeSlot.slotDate = :today AND a.timeSlot.startTime >= :nowTime)) GROUP BY a.barber.id")
    List<Object[]> countFutureConfirmedAppointmentsByShopGroupedByBarber(
            @Param("shopId") Long shopId,
            @Param("today") LocalDate today,
            @Param("nowTime") LocalTime nowTime);

    @Query("SELECT COUNT(a) FROM Appointment a WHERE a.barber.id = :barberId AND a.status = 'CONFIRMED' AND (a.timeSlot.slotDate > :today OR (a.timeSlot.slotDate = :today AND a.timeSlot.startTime >= :nowTime))")
    long countFutureConfirmedAppointmentsByBarber(
            @Param("barberId") Long barberId,
            @Param("today") LocalDate today,
            @Param("nowTime") LocalTime nowTime);

}