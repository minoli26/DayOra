package com.dayora.finance.shared.domain;

import com.dayora.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** What one member owes for a shared expense. {@code transactionId} is set once recorded as a personal expense. */
@Getter
@Setter
@Entity
@Table(name = "shared_expense_shares")
public class SharedExpenseShare extends BaseEntity {

    @Column(name = "shared_expense_id", nullable = false)
    private UUID sharedExpenseId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "share_amount", nullable = false)
    private BigDecimal shareAmount;

    private BigDecimal percent;

    @Column(name = "transaction_id")
    private UUID transactionId;
}
