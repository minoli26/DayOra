package com.dayora.finance.transaction.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One-tap quick-add expense such as "Tea - Rs. 80" (E02-08). */
@Getter
@Setter
@Entity
@Table(name = "favourites")
public class Favourite extends UserOwnedEntity {

    @Column(nullable = false)
    private String label;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "wallet_id")
    private UUID walletId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private Transaction.PaymentMethod paymentMethod = Transaction.PaymentMethod.CASH;

    private String note;

    @Column(name = "use_count", nullable = false)
    private int useCount;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;
}
