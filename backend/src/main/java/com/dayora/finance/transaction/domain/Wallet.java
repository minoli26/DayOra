package com.dayora.finance.transaction.domain;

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

/** A place money is kept: cash, a bank account or an e-wallet (E02-07). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "wallets")
public class Wallet extends UserOwnedEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type = Type.CASH;

    @Column(name = "opening_balance", nullable = false)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean archived;

    public enum Type { CASH, BANK, EWALLET, CREDIT_CARD, SAVINGS }
}
