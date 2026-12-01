package com.barber.resevation.repository;

import com.barber.resevation.entity.TimeSlot;
import jakarta.persistence.LockModeType;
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


    List<TimeSlot> findByShopIdAndSlotDateAndActiveTrueAndBookedFalseOrderByStartTimeAsc(Long shopId, LocalDate slotDate);

    // --- SİSTEM GENELİ OTOMATİK TEMİZLEYİCİ (CRON) ---
    @Modifying
    @Transactional
    @Query("DELETE FROM TimeSlot t WHERE t.slotDate < :today AND (t.booked = false OR t.booked IS NULL) AND NOT EXISTS (SELECT a FROM Appointment a WHERE a.timeSlot = t)")
    int deletePastUnbookedSlots(@Param("today") LocalDate today);

    // --- BELİRLİ BİR DÜKKANIN SEÇİLEN GÜNDEKİ BOŞ SLOTLARINI TEMİZLEME (GÜNÜ KAPATMA) ---
    @Modifying
    @Query("DELETE FROM TimeSlot t WHERE t.shop.id = :shop AND t.slotDate = :date AND t.booked = false")
    int deleteUnbookedSlotsByShopAndDate(
            @Param("shop") Long shopId,
            @Param("date") LocalDate date
    );

    @Query("SELECT COUNT(t) > 0 FROM TimeSlot t WHERE t.shop.id = :shopId AND t.slotDate = :date AND t.startTime < :endTime AND t.endTime > :startTime")
    boolean existsOverlappingSlot(
            @Param("shopId") Long shopId,
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TimeSlot t JOIN FETCH t.shop WHERE t.id = :id")
    Optional<TimeSlot> findByIdForUpdate(@Param("id") Long id);

    List<TimeSlot> findByShopIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
            Long shopId, LocalDate startDate, LocalDate endDate);
}