package com.barber.resevation.repository;

import com.barber.resevation.entity.Barber;
import org.springframework.data.jpa.repository.JpaRepository;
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
}