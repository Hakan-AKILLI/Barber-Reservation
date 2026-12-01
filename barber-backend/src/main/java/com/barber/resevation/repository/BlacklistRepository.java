package com.barber.resevation.repository;

import com.barber.resevation.entity.Blacklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlacklistRepository extends JpaRepository<Blacklist, Long> {
    boolean existsByShopIdAndCustomerPhone(Long shopId, String customerPhone);

    List<Blacklist> findByShopIdOrderByBannedAtDesc(Long shopId);

    Optional<Blacklist> findByIdAndShopId(Long id, Long shopId);
}
