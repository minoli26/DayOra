package com.dayora.finance.recurring.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One generated occurrence of a recurring item: a bill to pay or an income expected on a date. */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "bill_instances")
public class BillInstance extends UserOwnedEntity {

    @Column(name = "recurring_id", nullable = false)
    private UUID recurringId;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    @Column(name = "transaction_id")
    private UUID transactionId;

    @Column(name = "settled_at")
    private Instant settledAt;

    /** PENDING = to pay / expected, PAID = paid / received, SKIPPED = ignored this time. */
    public enum Status { PENDING, PAID, SKIPPED }
}
