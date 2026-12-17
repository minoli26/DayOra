package com.dayora.personal.domain;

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

/** A shopping list item; buying it can record an expense (E17-05). */
@Getter
@Setter
@Entity
@Table(name = "shopping_items")
public class ShoppingItem extends UserOwnedEntity {

    public enum Kind { GROCERY, HOUSEHOLD, PERSONAL_CARE, STATIONERY, OTHER }

    @Column(nullable = false)
    private String name;

    private String quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Kind kind = Kind.OTHER;

    @Column(name = "estimated_price")
    private BigDecimal estimatedPrice;

    @Column(nullable = false)
    private boolean bought;

    @Column(name = "bought_at")
    private Instant boughtAt;

    private BigDecimal price;

    @Column(name = "transaction_id")
    private UUID transactionId;

    @Column(name = "category_name")
    private String categoryName;
}
