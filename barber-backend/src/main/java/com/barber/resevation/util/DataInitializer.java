package com.barber.resevation.util;

import com.barber.resevation.entity.Admin;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.repository.BarberRepository;
import com.barber.resevation.repository.ShopRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Component
public class DataInitializer implements CommandLineRunner {

    private final AdminRepository adminRepository;
    private final ShopRepository shopRepository;
    private final BarberRepository barberRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            AdminRepository adminRepository,
            ShopRepository shopRepository,
            BarberRepository barberRepository,
            PasswordEncoder passwordEncoder) {
        this.adminRepository = adminRepository;
        this.shopRepository = shopRepository;
        this.barberRepository = barberRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) throws Exception {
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

            // 2. Bu dükkana ait Ana Admini Oluştur
            Admin admin = new Admin();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("123456"));
            admin.setShop(shop);
            adminRepository.save(admin);

            // 3. Bu dükkana ait varsayılan ilk çalışanı oluştur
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

            System.out.println("SİSTEM BİLGİSİ: İlk Dükkan, Ana Admin ve Varsayılan Çalışan başarıyla oluşturuldu!");
        }
    }
}