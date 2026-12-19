package com.dayora.finance.savings.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Money put into (positive) or taken out of (negative) a goal (E05-02). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "goal_contributions")
public class GoalContribution extends UserOwnedEntity {

    @Column(name = "goal_id", nullable = false)
    private UUID goalId;

    @Column(nullable = false)
    private BigDecimal amount;

    private String note;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;
}
