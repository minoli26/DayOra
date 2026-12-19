package com.dayora.common.security.limit;

import com.dayora.common.time.AppClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts events per key in a fixed time window (E29-02). The counters live in Redis, so they hold for every instance of
 * the backend. Without Redis each instance counts in memory: limits still work, only less strictly.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    private static final int MAX_KEYS = 50_000;
    /** Counting and setting the expiry in one step: a crash in between can't leave a counter that never ends. */
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> HIT = new DefaultRedisScript<>("""
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            return {n, redis.call('PTTL', KEYS[1])}
            """, List.class);

    private final StringRedisTemplate redis;
    private final AppClock clock;
    private final Map<String, Window> memory = new ConcurrentHashMap<>();

    private record Window(long count, Instant ends) {
    }

    /** @param retryAfterSeconds time until the window ends */
    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    public RateLimiter(ObjectProvider<StringRedisTemplate> redis, AppClock clock,
                       @Value("${spring.cache.type:redis}") String cacheType) {
        this.redis = "redis".equalsIgnoreCase(cacheType) ? redis.getIfAvailable() : null;
        this.clock = clock;
    }

    /** Counts one event and tells whether it is still within the limit. */
    public Decision hit(String key, int limit, Duration window) {
        if (redis != null) {
            try {
                List<?> r = redis.execute(HIT, List.of(name(key)), String.valueOf(window.toMillis()));
                return decision(((Number) r.get(0)).longValue(), limit, ((Number) r.get(1)).longValue());
            } catch (RuntimeException ex) {
                log.warn("Rate limit falls back to memory: {}", ex.getMessage());
            }
        }
        Instant now = clock.now();
        if (memory.size() > MAX_KEYS) {
            memory.values().removeIf(w -> !w.ends().isAfter(now));
        }
        Window w = memory.compute(key, (k, old) -> old == null || !old.ends().isAfter(now)
                ? new Window(1, now.plus(window)) : new Window(old.count() + 1, old.ends()));
        return decision(w.count(), limit, Duration.between(now, w.ends()).toMillis());
    }

    public void reset(String key) {
        memory.remove(key);
        if (redis != null) {
            try {
                redis.delete(name(key));
            } catch (RuntimeException ex) {
                log.warn("Rate limit reset failed: {}", ex.getMessage());
            }
        }
    }

    private static String name(String key) {
        return "dayora::limit::" + key;
    }

    private static Decision decision(long count, int limit, long millisLeft) {
        return new Decision(count <= limit, Math.max(1, (millisLeft + 999) / 1000));
    }
}
