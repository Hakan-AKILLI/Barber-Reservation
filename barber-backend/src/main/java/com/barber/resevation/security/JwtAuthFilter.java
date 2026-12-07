package com.barber.resevation.security;

import com.barber.resevation.entity.Admin;
import com.barber.resevation.repository.AdminRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AdminRepository adminRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        // İstekte Authorization başlığı yoksa veya "Bearer " ile başlamıyorsa diğer filtrelere geç
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);

        try {
            Claims claims = jwtService.parseClaims(jwt);
            String username = claims.getSubject();
            Integer tokenVersion = claims.get("tv", Integer.class);

            if (username != null
                    && tokenVersion != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {
                Optional<Admin> adminOpt = adminRepository.findWithShopByUsername(username);
                if (adminOpt.isPresent() && tokenVersion == adminOpt.get().getSafeTokenVersion()) {
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            username, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                    );
                    authToken.setDetails(adminOpt.get());
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        } catch (Exception e) {
            logger.warn("JWT doğrulama hatası: " + e.getMessage());
        }
        filterChain.doFilter(request, response);
    }
}
