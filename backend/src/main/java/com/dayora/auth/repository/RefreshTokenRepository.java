package com.dayora.auth.repository;

import com.dayora.auth.domain.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Locked until the transaction ends, so the same token can't be exchanged twice at the same moment. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
    Optional<RefreshToken> lockByTokenHash(String tokenHash);

    boolean existsBySessionIdAndRevokedAtIsNull(UUID sessionId);

    @Query("select distinct t.sessionId from RefreshToken t where t.userId = :userId and t.revokedAt is null")
    Set<UUID> openSessions(UUID userId);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.sessionId in :sessionIds and t.revokedAt is null")
    int revokeSessions(Collection<UUID> sessionIds, Instant now);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :before")
    int deleteExpired(Instant before);
}
