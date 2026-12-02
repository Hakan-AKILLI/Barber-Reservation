package com.barber.resevation.util;

import com.barber.resevation.entity.Admin;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.repository.BarberRepository;
import com.barber.resevation.repository.ShopRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    private final AdminRepository adminRepository;
    private final ShopRepository shopRepository;
    private final BarberRepository barberRepository;
    private final PasswordEncoder passwordEncoder;
    private final String seedAdminUsername;
    private final String seedAdminPassword;

    public DataInitializer(
            AdminRepository adminRepository,
            ShopRepository shopRepository,
            BarberRepository barberRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.admin-username:admin}") String seedAdminUsername,
            @Value("${app.seed.admin-password:12345678}") String seedAdminPassword) {
        this.adminRepository = adminRepository;
        this.shopRepository = shopRepository;
        this.barberRepository = barberRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedAdminUsername = seedAdminUsername;
        this.seedAdminPassword = seedAdminPassword;
    }

    @Override
    public void run(String... args) {
        // Eğer veritabanında hiç dükkan yoksa ilk dükkanı, admini ve varsayılan çalışanı oluştur
        if (shopRepository.count() == 0) {

            // 1. İlk Dükkanı Oluştur
            Shop shop = new Shop();
            shop.setName("Admin Shop");
            shop.setSlug("Admin-Shop");
            shop.setPhone("0555 444 33 22");
            shop.setAddress("Ankara, Türkiye");
            shop.setActive(true);
            shopRepository.save(shop);

            // 2. Ana Admini Oluştur
            Admin admin = new Admin();
            admin.setUsername(seedAdminUsername);
            admin.setPassword(passwordEncoder.encode(seedAdminPassword));
            admin.setShop(shop);
            adminRepository.save(admin);

            // 3. İlk çalışanı oluştur
            Barber defaultBarber = Barber.builder()
                    .shop(shop)
                    .name("Baş Berber")
                    .phone("0555 444 33 22")
                    .specialty("Saç / Sakal")
                    .defaultStartTime(LocalTime.of(10, 0))
                    .defaultEndTime(LocalTime.of(20, 0))
                    .defaultSlotDuration(45)
                    .dayOff(DayOfWeek.SUNDAY)
                    .active(true)
                    .deleted(false)
                    .build();
            barberRepository.save(defaultBarber);

            log.info("İlk dükkan, yönetici hesabı ({}) ve varsayılan çalışan oluşturuldu.", seedAdminUsername);
        }
    }
}
