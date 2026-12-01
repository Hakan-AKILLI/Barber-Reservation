package com.barber.resevation.controller;

import com.barber.resevation.dto.AdminProfileResponse;
import com.barber.resevation.dto.AuthRequest;
import com.barber.resevation.entity.Admin;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.security.CurrentAdminService;
import com.barber.resevation.security.JwtService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentAdminService currentAdminService; // alanlara ekle
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthRequest request) {
        Optional<Admin> adminOptional = adminRepository.findByUsername(request.getUsername());
        if (adminOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Kullanıcı adı veya şifre hatalı..");
        }
        Admin admin = adminOptional.get();
        if (!passwordEncoder.matches(request.getPassword(), admin.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Kullanıcı adı veya şifre hatalı.!");
        }

        String token = jwtService.generateToken(admin.getUsername());
        return ResponseEntity.ok(Map.of("token", token));
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me")
    public ResponseEntity<AdminProfileResponse> getCurrentAdminProfile() {
        Admin admin = currentAdminService.getCurrentAdmin();
        return ResponseEntity.ok(AdminProfileResponse.builder()
                .id(admin.getId())
                .username(admin.getUsername())
                .shopId(admin.getShop()
                        .getId())
                .shopName(admin.getShop()
                        .getName())
                .shopSlug(admin.getShop()
                        .getSlug())
                .build());
    }
}
