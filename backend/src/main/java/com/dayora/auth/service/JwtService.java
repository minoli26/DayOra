package com.dayora.auth.service;

import com.dayora.auth.domain.User;
import com.dayora.common.config.DayoraProperties;
import com.dayora.common.security.AuthPrincipal;
import com.dayora.common.security.RevokedSessions;
import com.dayora.common.security.TokenAuthenticator;
import com.dayora.common.time.AppClock;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/** Issues and validates short-lived HS256 access tokens (E01-02). Plugs into platform security. */
@Service
public class JwtService implements TokenAuthenticator {

    private static final String ISSUER = "dayora";

    private final SecretKey key;
    private final Duration accessTtl;
    private final AppClock clock;
    private final RevokedSessions revoked;

    public JwtService(DayoraProperties props, AppClock clock, RevokedSessions revoked) {
        byte[] secret = props.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (secret.length < 32) {
            throw new IllegalStateException("dayora.jwt.secret must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(secret);
        this.accessTtl = Duration.ofMinutes(props.jwt().accessTokenMinutes());
        this.clock = clock;
        this.revoked = revoked;
    }

    public String issueAccessToken(User user, UUID sessionId) {
        Instant now = clock.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim("sid", sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTtl)))
                .signWith(key)
                .compact();
    }

    public long accessTokenSeconds() {
        return accessTtl.toSeconds();
    }

    @Override
    public Optional<AuthPrincipal> authenticate(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(ISSUER)
                    .clock(() -> Date.from(clock.now()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String sid = claims.get("sid", String.class);
            UUID session = sid == null ? null : UUID.fromString(sid);
            if (session != null && revoked.contains(session)) {
                return Optional.empty();
            }
            return Optional.of(new AuthPrincipal(UUID.fromString(claims.getSubject()),
                    claims.get("email", String.class), claims.get("role", String.class), session));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
