package com.dayora.auth.service;

import com.dayora.auth.domain.RefreshToken;
import com.dayora.auth.repository.PasswordResetTokenRepository;
import com.dayora.auth.repository.RefreshTokenRepository;
import com.dayora.common.config.DayoraProperties;
import com.dayora.common.security.SessionsRevoked;
import com.dayora.common.time.AppClock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

/** Opens and ends login sessions. Ending one revokes its refresh tokens, access tokens and live connections. */
@Service
public class SessionService {

    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final ApplicationEventPublisher events;
    private final AppClock clock;
    private final Duration refreshTtl;

    public SessionService(RefreshTokenRepository refreshTokens, PasswordResetTokenRepository resetTokens,
                          ApplicationEventPublisher events, AppClock clock, DayoraProperties props) {
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.events = events;
        this.clock = clock;
        this.refreshTtl = Duration.ofDays(props.jwt().refreshTokenDays());
    }

    /** Stores a new refresh token for the session and returns it; only its hash is kept. */
    @Transactional
    public String issueRefreshToken(UUID userId, UUID sessionId) {
        String raw = Tokens.random();
        RefreshToken refresh = new RefreshToken();
        refresh.setUserId(userId);
        refresh.setSessionId(sessionId);
        refresh.setTokenHash(Tokens.sha256(raw));
        refresh.setExpiresAt(clock.now().plus(refreshTtl));
        refreshTokens.save(refresh);
        return raw;
    }

    @Transactional(readOnly = true)
    public boolean isOpen(UUID sessionId) {
        return refreshTokens.existsBySessionIdAndRevokedAtIsNull(sessionId);
    }

    @Transactional
    public void end(UUID sessionId) {
        end(Set.of(sessionId));
    }

    /** @param except a session that stays open, or null */
    @Transactional
    public void endAll(UUID userId, UUID except) {
        Set<UUID> open = refreshTokens.openSessions(userId);
        open.remove(except);
        end(open);
    }

    private void end(Set<UUID> sessions) {
        if (!sessions.isEmpty()) {
            refreshTokens.revokeSessions(sessions, clock.now());
            events.publishEvent(new SessionsRevoked(Set.copyOf(sessions)));
        }
    }

    /** Expired tokens are useless; without this the tables would grow with every refresh. */
    @Transactional
    @Scheduled(cron = "${dayora.jobs.token-cleanup:0 50 3 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void deleteExpired() {
        refreshTokens.deleteExpired(clock.now());
        resetTokens.deleteExpired(clock.now());
    }
}
