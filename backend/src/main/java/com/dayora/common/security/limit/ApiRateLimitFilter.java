package com.dayora.common.security.limit;

import com.dayora.common.api.ApiError;
import com.dayora.common.security.AuthPrincipal;
import com.dayora.common.security.limit.RateLimiter.Decision;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Limits API requests per minute (E29-02): per user when logged in, otherwise per address. Runs after the token was
 * checked. Not a Spring bean on purpose, so it only runs inside the security filter chain.
 */
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiter limiter;
    private final ObjectMapper json;
    private final int perUser;
    private final int perAddress;

    public ApiRateLimitFilter(RateLimiter limiter, ObjectMapper json, int perUser, int perAddress) {
        this.limiter = limiter;
        this.json = json;
        this.perUser = perUser;
        this.perAddress = perAddress;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !req.getRequestURI().startsWith("/api/") || req.getRequestURI().equals("/api/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Decision d = auth != null && auth.getPrincipal() instanceof AuthPrincipal p
                ? limiter.hit("api:user:" + p.userId(), perUser, WINDOW)
                : limiter.hit("api:address:" + req.getRemoteAddr(), perAddress, WINDOW);
        if (d.allowed()) {
            chain.doFilter(req, res);
            return;
        }
        res.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        res.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(d.retryAfterSeconds()));
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(res.getOutputStream(), new ApiError("RATE_LIMITED",
                "Too many requests. Wait a moment and try again.", 429, req.getRequestURI(), Instant.now(), List.of()));
    }
}
