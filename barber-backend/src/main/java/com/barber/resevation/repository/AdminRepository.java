package com.barber.resevation.repository;

import com.barber.resevation.entity.Admin;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Long> {

    Optional<Admin> findByUsername(String username);

    @EntityGraph(attributePaths = "shop")
    Optional<Admin> findWithShopByUsername(String username);

    List<Admin> findByShopId(Long shopId);
}