package com.barber.resevation.repository;

import com.barber.resevation.entity.TimeSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    // Pessimistic lock ile slot kilitleme (shop + barber birlikte çekilir)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TimeSlot t JOIN FETCH t.shop JOIN FETCH t.barber WHERE t.id = :id")
    Optional<TimeSlot> findByIdForUpdate(@Param("id") Long id);

    // Admin: dükkanın tüm çalışanlarının tarih aralığındaki aktif slotları
    @EntityGraph(attributePaths = "barber")
    List<TimeSlot> findByShopIdAndActiveTrueAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
            Long shopId, LocalDate startDate, LocalDate endDate);

    // Admin: toplu slot üretiminde aktif + pasif tüm mevcut slotları tek sorguda çekmek için
    @EntityGraph(attributePaths = "barber")
    List<TimeSlot> findByShopIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
            Long shopId, LocalDate startDate, LocalDate endDate);

    // Admin: sadece belirli bir çalışanın tarih aralığındaki aktif slotları
    @EntityGraph(attributePaths = "barber")
    List<TimeSlot> findByShopIdAndBarberIdAndActiveTrueAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
            Long shopId, Long barberId, LocalDate startDate, LocalDate endDate);

    @EntityGraph(attributePaths = "barber")
    List<TimeSlot> findByShopIdAndBarberIdAndSlotDateAndActiveTrueOrderByStartTimeAsc(
            Long shopId, Long barberId, LocalDate slotDate);

    List<TimeSlot> findByBarberIdAndSlotDate(Long barberId, LocalDate slotDate);

    Optional<TimeSlot> findByBarberIdAndSlotDateAndStartTime(
            Long barberId, LocalDate slotDate, LocalTime startTime);

    List<TimeSlot> findByBarberIdAndSlotDateGreaterThanEqualAndBookedFalseAndActiveTrue(
            Long barberId, LocalDate fromDate);

    // Çakışma kontrolü (artık barber_id bazında ve sadece aktif slotlar)
    @Query("SELECT COUNT(t) > 0 FROM TimeSlot t WHERE t.barber.id = :barberId AND t.slotDate = :date AND t.active = true AND t.startTime < :endTime AND t.endTime > :startTime")
    boolean existsOverlappingSlot(
            @Param("barberId") Long barberId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime);

    // Cron: geçmiş tarihli boş ve randevu bağlantısız slotları temizle
    @Modifying
    @Transactional
    @Query("DELETE FROM TimeSlot t WHERE t.slotDate < :today AND t.booked = false AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deletePastUnbookedSlots(@Param("today") LocalDate today);

    // Günü kapatma: dükkanın tüm çalışanları için boş slotları sil (randevu geçmişi olmayanlar)
    @Modifying
    @Query("DELETE FROM TimeSlot t WHERE t.shop.id = :shopId AND t.slotDate = :date AND t.booked = false AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deleteUnbookedSlotsByShopAndDate(@Param("shopId") Long shopId, @Param("date") LocalDate date);

    // Günü kapatma: iptal edilmiş randevu geçmişi olan boş slotları pasife al
    @Modifying
    @Query("UPDATE TimeSlot t SET t.active = false WHERE t.shop.id = :shopId AND t.slotDate = :date AND t.booked = false AND t.active = true AND EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deactivateUnbookedSlotsWithAppointmentsByShopAndDate(@Param("shopId") Long shopId, @Param("date") LocalDate date);

    // Günü kapatma: sadece seçili çalışanın boş slotlarını sil
    @Modifying
    @Query("DELETE FROM TimeSlot t WHERE t.barber.id = :barberId AND t.slotDate = :date AND t.booked = false AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deleteUnbookedSlotsByBarberAndDate(@Param("barberId") Long barberId, @Param("date") LocalDate date);

    @Modifying
    @Query("UPDATE TimeSlot t SET t.active = false WHERE t.barber.id = :barberId AND t.slotDate = :date AND t.booked = false AND t.active = true AND EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deactivateUnbookedSlotsWithAppointmentsByBarberAndDate(@Param("barberId") Long barberId, @Param("date") LocalDate date);

    // İzin aralığındaki boş slotları temizle
    @Modifying
    @Query("DELETE FROM TimeSlot t WHERE t.barber.id = :barberId AND t.slotDate BETWEEN :startDate AND :endDate AND t.booked = false AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deleteUnbookedSlotsByBarberAndDateRange(
            @Param("barberId") Long barberId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Modifying
    @Query("UPDATE TimeSlot t SET t.active = false WHERE t.barber.id = :barberId AND t.slotDate BETWEEN :startDate AND :endDate AND t.booked = false AND t.active = true AND EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deactivateUnbookedSlotsWithAppointmentsByBarberAndDateRange(
            @Param("barberId") Long barberId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // Çalışan silinince bugünden sonraki boş slotları temizle
    @Modifying
    @Query("DELETE FROM TimeSlot t WHERE t.barber.id = :barberId AND t.slotDate >= :fromDate AND t.booked = false AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deleteFutureUnbookedSlotsByBarber(@Param("barberId") Long barberId, @Param("fromDate") LocalDate fromDate);

    @Modifying
    @Query("UPDATE TimeSlot t SET t.active = false WHERE t.barber.id = :barberId AND t.slotDate >= :fromDate AND t.booked = false AND t.active = true AND EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deactivateFutureUnbookedSlotsWithAppointmentsByBarber(@Param("barberId") Long barberId, @Param("fromDate") LocalDate fromDate);
}