package com.dayora.sync;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.sync.SyncService.Outcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** Proof that a change made on a device was applied, and with what result (E28-04). */
@Getter
@Setter
@Entity
@Table(name = "sync_receipts")
public class SyncReceipt extends UserOwnedEntity {

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Outcome outcome;

    @Column(name = "transaction_id")
    private UUID transactionId;
}
