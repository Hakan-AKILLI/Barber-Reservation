package com.barber.resevation.controller;

import com.barber.resevation.dto.response.AdminProfileResponse;
import com.barber.resevation.dto.request.AuthRequest;
import com.barber.resevation.entity.Admin;
import com.barber.resevation.exception.ErrorResponse;
import com.barber.resevation.repository.AdminRepository;
import com.barber.resevation.security.CurrentAdminService;
import com.barber.resevation.security.JwtService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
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

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Kullanıcı adı veya şifre hatalı.";

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentAdminService currentAdminService;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody AuthRequest request,
            HttpServletRequest httpRequest) {
        Optional<Admin> adminOptional = adminRepository.findByUsername(request.getUsername());
        if (adminOptional.isEmpty()
                || !passwordEncoder.matches(request.getPassword(), adminOptional.get().getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.builder()
                            .timestamp(LocalDateTime.now(ZoneId.of("Europe/Istanbul")))
                            .status(HttpStatus.UNAUTHORIZED.value())
                            .error(HttpStatus.UNAUTHORIZED.getReasonPhrase())
                            .message(INVALID_CREDENTIALS_MESSAGE)
                            .path(httpRequest.getRequestURI())
                            .build());
        }

        Admin admin = adminOptional.get();
        String token = jwtService.generateToken(admin.getUsername(), admin.getSafeTokenVersion());
        return ResponseEntity.ok(Map.of("token", token));
    }

    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me")
    public ResponseEntity<AdminProfileResponse> getCurrentAdminProfile() {
        Admin admin = currentAdminService.getCurrentAdmin();
        return ResponseEntity.ok(AdminProfileResponse.builder()
                .id(admin.getId())
                .username(admin.getUsername())
                .shopId(admin.getShop().getId())
                .shopName(admin.getShop().getName())
                .shopSlug(admin.getShop().getSlug())
                .build());
    }
}
