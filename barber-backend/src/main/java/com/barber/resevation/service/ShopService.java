package com.barber.resevation.service;


import com.barber.resevation.dto.request.PlatformCreateShopRequest;
import com.barber.resevation.dto.request.ShopUpdateRequest;
import com.barber.resevation.dto.response.ShopResponse;
import com.barber.resevation.entity.Admin;
import com.barber.resevation.entity.Barber;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.repository.BarberRepository;
import com.barber.resevation.repository.ShopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Set;


@Service
@RequiredArgsConstructor
public class ShopService {

    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "api", "platform");

    private final ShopRepository shopRepository;
    private final AdminRepository adminRepository;
    private final BarberRepository barberRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public ShopResponse getShopBySlug(String slug) {
        String normalizedLookup = slug == null ? "" : slug.trim();
        Shop shop = shopRepository.findBySlugIgnoreCase(normalizedLookup)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));
        return ShopResponse.from(shop);
    }

    @Transactional
    public Shop updateShopDetails(Long shopId, ShopUpdateRequest request) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        shop.setName(request.getName().trim());
        shop.setPhone(normalizeOptional(request.getPhone()));
        shop.setAddress(normalizeOptional(request.getAddress()));

        return shopRepository.save(shop);
    }

    @Transactional
    public Shop updateShopStatus(Long shopId, boolean isActive) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        shop.setActive(isActive);
        return shopRepository.save(shop);
    }

    @Transactional
    public ShopResponse createShopWithAdmin(PlatformCreateShopRequest request) {
        String normalizedSlug = normalizeSlug(request.getSlug());
        if (normalizedSlug.length() < 2) {
            throw new IllegalArgumentException("Geçerli bir slug giriniz.");
        }
        if (RESERVED_SLUGS.contains(normalizedSlug)) {
            throw new IllegalArgumentException("Bu slug sistem tarafından ayrılmıştır.");
        }
        if (shopRepository.existsBySlugIgnoreCase(normalizedSlug)) {
            throw new IllegalStateException("Bu slug zaten kullanılıyor: " + normalizedSlug);
        }

        String trimmedUsername = request.getAdminUsername().trim();
        if (adminRepository.findByUsername(trimmedUsername).isPresent()) {
            throw new IllegalStateException("Bu yönetici kullanıcı adı zaten kullanılıyor.");
        }

        Shop shop = Shop.builder()
                .name(request.getShopName().trim())
                .slug(normalizedSlug)
                .phone(normalizeOptional(request.getPhone()))
                .address(normalizeOptional(request.getAddress()))
                .coverImageUrl(normalizeOptional(request.getCoverImageUrl()))
                .isActive(true)
                .build();
        Shop savedShop = shopRepository.save(shop);

        Admin admin = Admin.builder()
                .username(trimmedUsername)
                .password(passwordEncoder.encode(request.getAdminPassword()))
                .tokenVersion(0)
                .shop(savedShop)
                .build();
        adminRepository.save(admin);

        String initialBarberName = normalizeOptional(request.getInitialBarberName());
        if (initialBarberName != null) {
            Barber barber = Barber.builder()
                    .shop(savedShop)
                    .name(initialBarberName)
                    .phone(savedShop.getPhone())
                    .specialty(normalizeOptional(request.getInitialBarberSpecialty()))
                    .defaultStartTime(LocalTime.of(10, 0))
                    .defaultEndTime(LocalTime.of(20, 0))
                    .defaultSlotDuration(45)
                    .dayOff(DayOfWeek.SUNDAY)
                    .active(true)
                    .deleted(false)
                    .build();
            barberRepository.save(barber);
        }

        return ShopResponse.from(savedShop);
    }

    @Transactional
    public ShopResponse updateShopCoverImage(Long shopId, String coverImageUrl) {
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        shop.setCoverImageUrl(normalizeOptional(coverImageUrl));
        return ShopResponse.from(shopRepository.save(shop));
    }

    private String normalizeSlug(String raw) {
        if (raw == null) {
            return "";
        }
        String mapped = raw.trim()
                .replace('ç', 'c').replace('Ç', 'c')
                .replace('ğ', 'g').replace('Ğ', 'g')
                .replace('ı', 'i').replace('İ', 'i').replace('I', 'i')
                .replace('ö', 'o').replace('Ö', 'o')
                .replace('ş', 's').replace('Ş', 's')
                .replace('ü', 'u').replace('Ü', 'u')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return mapped;
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
