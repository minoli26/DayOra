package com.dayora.auth.service;

import com.dayora.auth.domain.User;
import com.dayora.common.config.DayoraProperties;
import com.dayora.common.security.RevokedSessions;
import com.dayora.common.time.AppClock;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E01-02: short-lived access tokens. */
class JwtServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");

    private static DayoraProperties props(String secret) {
        return new DayoraProperties("Asia/Colombo", "http://localhost", List.of(),
                new DayoraProperties.Jwt(secret, 15, 14), null, null, null);
    }

    private static User user() {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
        u.setEmail("nimal@test.lk");
        u.setName("Nimal");
        return u;
    }

    private static final UUID SESSION = UUID.randomUUID();
    private final RevokedSessions revoked = mock(RevokedSessions.class);
    private final String secret = "unit-test-secret-unit-test-secret-unit-test-secret";

    @Test
    void issuedTokenAuthenticates() {
        var jwt = new JwtService(props(secret), AppClock.fixed(NOW, ZONE), revoked);
        User u = user();

        var principal = jwt.authenticate(jwt.issueAccessToken(u, SESSION));

        assertThat(principal).isPresent();
        assertThat(principal.get().userId()).isEqualTo(u.getId());
        assertThat(principal.get().email()).isEqualTo("nimal@test.lk");
        assertThat(principal.get().role()).isEqualTo("USER");
        assertThat(principal.get().sessionId()).isEqualTo(SESSION);
        assertThat(jwt.accessTokenSeconds()).isEqualTo(900);
    }

    @Test
    void tokenOfAnEndedSessionIsRejected() {
        var jwt = new JwtService(props(secret), AppClock.fixed(NOW, ZONE), revoked);
        String token = jwt.issueAccessToken(user(), SESSION);
        when(revoked.contains(SESSION)).thenReturn(true);
        assertThat(jwt.authenticate(token)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        String token = new JwtService(props(secret), AppClock.fixed(NOW, ZONE), revoked).issueAccessToken(user(), SESSION);
        var later = new JwtService(props(secret), AppClock.fixed(NOW.plusSeconds(16 * 60), ZONE), revoked);

        assertThat(later.authenticate(token)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = new JwtService(props(secret), AppClock.fixed(NOW, ZONE), revoked).issueAccessToken(user(), SESSION);
        var other = new JwtService(props(secret + "-other"), AppClock.fixed(NOW, ZONE), revoked);

        assertThat(other.authenticate(token)).isEmpty();
        assertThat(other.authenticate("not-a-jwt")).isEmpty();
    }

    @Test
    void shortSecretIsRefused() {
        assertThatThrownBy(() -> new JwtService(props("short"), AppClock.fixed(NOW, ZONE), revoked))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void tokensAreHashedDeterministically() {
        String raw = Tokens.random();
        assertThat(Tokens.sha256(raw)).hasSize(64).isEqualTo(Tokens.sha256(raw));
        assertThat(Tokens.random()).isNotEqualTo(raw);
    }
}
