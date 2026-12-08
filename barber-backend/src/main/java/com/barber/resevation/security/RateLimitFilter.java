package com.barber.resevation.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Istanbul");
    private static final long WINDOW_MS = 60_000L;
    private static final int LOGIN_LIMIT_PER_MIN = 10;
    private static final int CANCEL_LIMIT_PER_MIN = 10;
    private static final int BOOKING_LIMIT_PER_MIN = 20;
    private static final int PLATFORM_LIMIT_PER_MIN = 10;
    private static final int CLEANUP_EVERY_N_REQUESTS = 200;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final boolean enabled;
    private final boolean trustProxy;
    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();
    private final AtomicInteger requestCounter = new AtomicInteger(0);

    public RateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.trust-proxy:false}") boolean trustProxy) {
        this.enabled = enabled;
        this.trustProxy = trustProxy;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        RuleMatch rule = matchRule(request);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = extractClientIp(request);
        String bucketKey = rule.bucket() + ":" + clientIp;
        long now = System.currentTimeMillis();

        if (!tryAcquire(bucketKey, rule.limit(), now)) {
            writeTooManyRequests(response, request.getRequestURI());
            return;
        }

        if (requestCounter.incrementAndGet() % CLEANUP_EVERY_N_REQUESTS == 0) {
            evictExpiredEntries(now);
        }

        filterChain.doFilter(request, response);
    }

    private RuleMatch matchRule(HttpServletRequest request) {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        if (uri == null) {
            return null;
        }
        while (uri.length() > 1 && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }

        if (HttpMethod.POST.matches(method) && "/api/v1/auth/login".equals(uri)) {
            return new RuleMatch("login", LOGIN_LIMIT_PER_MIN);
        }
        if (HttpMethod.DELETE.matches(method) && uri.startsWith("/api/v1/appointments/cancel/")) {
            return new RuleMatch("cancel", CANCEL_LIMIT_PER_MIN);
        }
        if (HttpMethod.POST.matches(method) && "/api/v1/appointments".equals(uri)) {
            return new RuleMatch("book", BOOKING_LIMIT_PER_MIN);
        }
        if ("/api/v1/platform".equals(uri) || uri.startsWith("/api/v1/platform/")) {
            return new RuleMatch("platform", PLATFORM_LIMIT_PER_MIN);
        }
        return null;
    }

    private boolean tryAcquire(String key, int limit, long now) {
        if (!requestWindows.containsKey(key) && requestWindows.size() >= MAX_TRACKED_KEYS) {
            evictExpiredEntries(now);
            if (!requestWindows.containsKey(key) && requestWindows.size() >= MAX_TRACKED_KEYS) {
                return false;
            }
        }
        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            long cutoff = now - WINDOW_MS;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private void evictExpiredEntries(long now) {
        long cutoff = now - WINDOW_MS;
        requestWindows.entrySet().removeIf(entry -> {
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                    deque.pollFirst();
                }
                return deque.isEmpty();
            }
        });
    }

    private String extractClientIp(HttpServletRequest request) {
        if (trustProxy) {
            String forwardedFor = request.getHeader("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                return forwardedFor.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private void writeTooManyRequests(HttpServletResponse response, String path) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json;charset=UTF-8");
        String safePath = path == null ? "" : path.replace("\\", "\\\\").replace("\"", "\\\"");
        String body = String.format(
                "{\"timestamp\":\"%s\",\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Çok fazla istek gönderdiniz. Lütfen bir dakika sonra tekrar deneyin.\",\"path\":\"%s\"}",
                LocalDateTime.now(SHOP_ZONE),
                safePath
        );
        response.getWriter().write(body);
    }

    private record RuleMatch(String bucket, int limit) {
    }
}
