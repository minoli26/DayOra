package com.dayora.finance.budget.domain;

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
import java.util.UUID;

/** Weekly or monthly spending limit for one category (incl. its sub-categories) or overall (E03-01). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "budgets")
public class Budget extends UserOwnedEntity {

    /** NULL means an overall budget across all categories. */
    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Period period;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private boolean rollover;

    @Column(nullable = false)
    private boolean active = true;

    public enum Period { WEEKLY, MONTHLY }
}
