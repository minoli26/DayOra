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

/**
 * One money movement. EXPENSE needs a category, INCOME an income type, TRANSFER a target wallet.
 * Transfers move money between wallets and never count as expense or income (E02-07).
 */
@Getter
@Setter
@Entity
@Table(name = "transactions")
public class Transaction extends UserOwnedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "wallet_id", nullable = false)
    private UUID walletId;

    @Column(name = "to_wallet_id")
    private UUID toWalletId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false)
    private PaymentMethod paymentMethod = PaymentMethod.CASH;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_type")
    private IncomeType incomeType;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    private String note;

    private String merchant;

    @Column(name = "receipt_key")
    private String receiptKey;

    public enum Type { EXPENSE, INCOME, TRANSFER }

    public enum PaymentMethod { CASH, CARD, BANK_TRANSFER, EWALLET, OTHER }

    public enum IncomeType { ALLOWANCE, SALARY, PART_TIME, SCHOLARSHIP, OTHER }
}
