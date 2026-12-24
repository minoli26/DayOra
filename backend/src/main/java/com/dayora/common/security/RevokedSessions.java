package com.dayora.common.security;

import com.dayora.common.config.DayoraProperties;
import com.dayora.common.time.AppClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sessions that ended while their access tokens were still valid. An entry is only needed until the last of those
 * tokens has expired. Shared through Redis so that every instance refuses them; each instance also remembers the ones
 * it ended itself, which keeps logout working when Redis is down.
 */
@Component
public class RevokedSessions {

    private static final Logger log = LoggerFactory.getLogger(RevokedSessions.class);

    private final StringRedisTemplate redis;
    private final AppClock clock;
    private final Duration keep;
    private final Map<UUID, Instant> memory = new ConcurrentHashMap<>();

    public RevokedSessions(ObjectProvider<StringRedisTemplate> redis, AppClock clock, DayoraProperties props,
                           @Value("${spring.cache.type:redis}") String cacheType) {
        this.redis = "redis".equalsIgnoreCase(cacheType) ? redis.getIfAvailable() : null;
        this.clock = clock;
        this.keep = Duration.ofMinutes(props.jwt().accessTokenMinutes() + 1);
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onRevoked(SessionsRevoked event) {
        Instant now = clock.now();
        memory.values().removeIf(until -> until.isBefore(now));
        for (UUID id : event.sessionIds()) {
            memory.put(id, now.plus(keep));
            if (redis != null) {
                try {
                    redis.opsForValue().set(name(id), "1", keep);
                } catch (RuntimeException ex) {
                    log.warn("Ended session is only known to this instance: {}", ex.getMessage());
                }
            }
        }
    }

    public boolean contains(UUID sessionId) {
        Instant until = memory.get(sessionId);
        if (until != null && until.isAfter(clock.now())) {
            return true;
        }
        if (redis == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redis.hasKey(name(sessionId)));
        } catch (RuntimeException ex) {
            log.warn("Ended sessions of other instances can't be checked: {}", ex.getMessage());
            return false;
        }
    }

    private static String name(UUID id) {
        return "dayora::ended-session::" + id;
    }
}
