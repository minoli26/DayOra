package com.dayora.auth.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Opaque refresh token; only its SHA-256 hash is stored so a database leak cannot be replayed. */
@Getter
@Setter
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends UserOwnedEntity {

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    /** Stays the same when the token is rotated; also part of the access tokens. */
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public boolean isActive(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }
}
