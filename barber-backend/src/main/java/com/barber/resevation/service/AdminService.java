package com.barber.resevation.service;

import com.barber.resevation.dto.AdminSecurityUpdateRequest;
import com.barber.resevation.dto.BlacklistResponse;
import com.barber.resevation.entity.Admin;
import com.barber.resevation.entity.Blacklist;
import com.barber.resevation.entity.Shop;
import com.barber.resevation.exception.ResourceNotFoundException;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.repository.BlacklistRepository;
import com.barber.resevation.repository.ShopRepository;
import com.barber.resevation.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final BlacklistRepository blacklistRepository;
    private final ShopRepository shopRepository;
    private final JwtService jwtService;

    @Transactional
    public String updateSecurityInfo(Long adminId, AdminSecurityUpdateRequest request) {
        Admin admin = adminRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Yönetici bulunamadı!"));

        // 1. Mevcut şifre doğru mu kontrol et
        if (!passwordEncoder.matches(request.getCurrentPassword(), admin.getPassword())) {
            throw new IllegalArgumentException("Mevcut şifrenizi yanlış girdiniz!");
        }

        // 2. Yeni kullanıcı adı başka bir admine ait mi kontrol et
        if (!admin.getUsername().equals(request.getUsername())
                && adminRepository.findByUsername(request.getUsername()).isPresent()) {
            throw new IllegalArgumentException("Bu kullanıcı adı zaten kullanılıyor.");
        }

        // 3. Kullanıcı adını güncelle
        admin.setUsername(request.getUsername());

        // 4. Yeni şifreyi BCrypt ile şifrele (hash) ve kaydet
        admin.setPassword(passwordEncoder.encode(request.getNewPassword()));

        adminRepository.save(admin);

        // 5. Kullanıcı adı değişmiş olabileceği için yeni JWT token üretip dön
        return jwtService.generateToken(admin.getUsername());
    }

    @Transactional
    public void banCustomer(Long shopId, String phone, String reason) {
        String normalizedPhone = (phone == null) ? "" : phone.trim();
        if (normalizedPhone.isEmpty()) {
            throw new IllegalArgumentException("Telefon numarası boş olamaz.");
        }
        if (!normalizedPhone.matches("^(05|5)[0-9]{9}$")) {
            throw new IllegalArgumentException("Geçerli bir Türkiye cep telefonu giriniz (Örn: 05xxxxxxxxx).");
        }

        // 1. Zaten banlı mı diye kontrol et
        if (blacklistRepository.existsByShopIdAndCustomerPhone(shopId, normalizedPhone)) {
            throw new IllegalArgumentException("Bu numara zaten kara listede.");
        }

        // 2. Dükkanı bul
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Dükkan bulunamadı!"));

        String normalizedReason = (reason == null || reason.isBlank())
                ? "Randevuya gelmedi"
                : reason.trim();

        // 3. Kara liste kaydını oluştur ve kaydet
        Blacklist blacklist = Blacklist.builder()
                .shop(shop)
                .customerPhone(normalizedPhone)
                .reason(normalizedReason)
                .bannedAt(LocalDateTime.now(ZoneId.of("Europe/Istanbul")))
                .build();

        blacklistRepository.save(blacklist);
    }
    @Transactional(readOnly = true)
    public List<BlacklistResponse> getBlacklist(Long shopId) {
        return blacklistRepository.findByShopIdOrderByBannedAtDesc(shopId).stream()
                .map(b -> BlacklistResponse.builder()
                        .id(b.getId())
                        .customerPhone(b.getCustomerPhone())
                        .reason(b.getReason())
                        .bannedAt(b.getBannedAt())
                        .build())
                .toList();
    }

    @Transactional
    public void unbanCustomer(Long shopId, Long blacklistId) {
        Blacklist entry = blacklistRepository.findByIdAndShopId(blacklistId, shopId)
                .orElseThrow(() -> new ResourceNotFoundException("Kara liste kaydı bulunamadı."));
        blacklistRepository.delete(entry);
    }
}