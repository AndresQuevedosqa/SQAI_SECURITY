package com.kraken.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitingFilter extends OncePerRequestFilter {
    private static final int MAX_REQUESTS_PER_MINUTE = 15;
    private static final long WINDOW_MILLIS = 60_000L;
    private final Map<String, UserRateLimit> userLimits = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (isRateLimitedValidationEndpoint(request)) {
            String userId = getUserId();
            if (userId != null) {
                UserRateLimit limit = userLimits.computeIfAbsent(userId, k -> new UserRateLimit());
                synchronized (limit) {
                    long now = Instant.now().toEpochMilli();
                    if (now - limit.windowStart > WINDOW_MILLIS) {
                        limit.windowStart = now;
                        limit.requestCount = 0;
                    }
                    if (limit.requestCount >= MAX_REQUESTS_PER_MINUTE) {
                        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                        response.getWriter().write("Rate limit exceeded: máximo 15 validaciones por minuto");
                        return;
                    }
                    limit.requestCount++;
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isRateLimitedValidationEndpoint(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        return "/api/v1/user-stories/invest/validate".equals(uri)
                || "/api/v1/user-stories/invest/validate-structure".equals(uri);
    }

    private String getUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() != null) {
            return auth.getName();
        }
        return null;
    }

    private static class UserRateLimit {
        long windowStart = Instant.now().toEpochMilli();
        int requestCount = 0;
    }
}
