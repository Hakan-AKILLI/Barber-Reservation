package com.barber.resevation.repository;

import com.barber.resevation.entity.Barber;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BarberRepository extends JpaRepository<Barber, Long> {

    // Admin listesi: silinmemiş tüm çalışanlar (aktif + pasif)
    List<Barber> findByShopIdAndDeletedFalseOrderByIdAsc(Long shopId);

    // Müşteri sayfası & toplu slot üretimi: sadece aktif ve silinmemiş çalışanlar
    List<Barber> findByShopIdAndActiveTrueAndDeletedFalseOrderByIdAsc(Long shopId);

    Optional<Barber> findByIdAndDeletedFalse(Long id);

    Optional<Barber> findByIdAndShopIdAndDeletedFalse(Long id, Long shopId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Barber b WHERE b.id = :id AND b.shop.id = :shopId AND b.deleted = false")
    Optional<Barber> findByIdAndShopIdAndDeletedFalseForUpdate(@Param("id") Long id, @Param("shopId") Long shopId);
}