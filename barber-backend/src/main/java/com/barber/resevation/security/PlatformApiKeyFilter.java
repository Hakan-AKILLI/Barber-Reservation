package com.barber.resevation.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@Component
public class PlatformApiKeyFilter extends OncePerRequestFilter {

    private static final String PLATFORM_PREFIX = "/api/v1/platform/";
    private static final String PLATFORM_ROOT = "/api/v1/platform";
    private static final String HEADER_NAME = "X-Platform-Key";

    private final String platformApiKey;

    public PlatformApiKeyFilter(@Value("${app.platform.api-key:}") String platformApiKey) {
        this.platformApiKey = platformApiKey;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String uri = request.getRequestURI();
        if (uri != null && (uri.startsWith(PLATFORM_PREFIX) || PLATFORM_ROOT.equals(uri))) {
            if (platformApiKey != null && !platformApiKey.isBlank()) {
                String providedKey = request.getHeader(HEADER_NAME);
                if (providedKey != null && MessageDigest.isEqual(
                        providedKey.getBytes(StandardCharsets.UTF_8),
                        platformApiKey.getBytes(StandardCharsets.UTF_8))) {
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            "platform-owner",
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_PLATFORM"))
                    );
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
