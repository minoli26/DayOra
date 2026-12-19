package com.dayora.sync;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface SyncReceiptRepository extends JpaRepository<SyncReceipt, UUID> {

    Optional<SyncReceipt> findByUserIdAndClientId(UUID userId, UUID clientId);

    /**
     * Reserves a client id. Returns 0 when it was used before. A second request with the same id waits here until
     * the first one is finished, so two tabs can't apply a change twice.
     */
    @Modifying
    @Query(value = """
            insert into sync_receipts (user_id, client_id, outcome) values (:userId, :clientId, 'APPLIED')
            on conflict (user_id, client_id) do nothing
            """, nativeQuery = true)
    int claim(UUID userId, UUID clientId);

    @Modifying
    @Query("delete from SyncReceipt r where r.createdAt < :before")
    int deleteOlderThan(Instant before);
}
