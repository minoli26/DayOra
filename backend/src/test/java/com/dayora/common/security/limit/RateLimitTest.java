package com.dayora.common.security.limit;

import com.dayora.common.security.AuthPrincipal;
import com.dayora.common.time.AppClock;
import com.dayora.common.security.limit.RateLimiter.Decision;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** E29-02: windows, resets and the request filter, with a clock the test controls. */
class RateLimitTest {

    private Instant now = Instant.parse("2026-12-21T10:00:00Z");
    private final RateLimiter limiter = limiter("none", null);

    @SuppressWarnings("unchecked")
    private RateLimiter limiter(String type, StringRedisTemplate redis) {
        AppClock clock = Mockito.mock(AppClock.class);
        Mockito.when(clock.now()).thenAnswer(i -> now);
        ObjectProvider<StringRedisTemplate> provider = Mockito.mock(ObjectProvider.class);
        Mockito.when(provider.getIfAvailable()).thenReturn(redis);
        return new RateLimiter(provider, clock, type);
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blocksAboveTheLimitUntilTheWindowEnds() {
        Duration window = Duration.ofMinutes(1);
        assertThat(limiter.hit("a", 2, window).allowed()).isTrue();
        assertThat(limiter.hit("a", 2, window).allowed()).isTrue();
        now = now.plusSeconds(20);
        assertThat(limiter.hit("a", 2, window)).isEqualTo(new Decision(false, 40));
        assertThat(limiter.hit("b", 2, window).allowed()).isTrue();
        now = now.plusSeconds(40);
        assertThat(limiter.hit("a", 2, window).allowed()).isTrue();
        limiter.hit("a", 2, window);
        limiter.reset("a");
        assertThat(limiter.hit("a", 2, window).allowed()).isTrue();
    }

    @Test
    void keepsCountingWhenRedisIsDown() {
        StringRedisTemplate broken = Mockito.mock(StringRedisTemplate.class, i -> {
            throw new IllegalStateException("down");
        });
        RateLimiter l = limiter("redis", broken);
        assertThat(l.hit("a", 1, Duration.ofMinutes(1)).allowed()).isTrue();
        assertThat(l.hit("a", 1, Duration.ofMinutes(1)).allowed()).isFalse();
    }

    @Test
    void theFilterCountsEachUserOnTheirOwn() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(limiter, new ObjectMapper().registerModule(new JavaTimeModule()), 2, 1);
        for (int user = 0; user < 2; user++) {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    new AuthPrincipal(UUID.randomUUID(), "x@y.lk", "USER", null), null, List.of()));
            assertThat(status(filter, "/api/today")).isEqualTo(200);
            assertThat(status(filter, "/api/today")).isEqualTo(200);
            assertThat(status(filter, "/api/today")).isEqualTo(429);
        }
        SecurityContextHolder.clearContext();
        assertThat(status(filter, "/api/auth/login")).isEqualTo(200);
        assertThat(status(filter, "/api/auth/login")).isEqualTo(429);
        assertThat(status(filter, "/api/health")).isEqualTo(200);
    }

    private static int status(ApiRateLimitFilter filter, String path) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", path), res, new MockFilterChain());
        if (res.getStatus() == 429) {
            assertThat(res.getHeader("Retry-After")).isNotNull();
            assertThat(res.getContentAsString()).contains("RATE_LIMITED");
        }
        return res.getStatus();
    }
}
