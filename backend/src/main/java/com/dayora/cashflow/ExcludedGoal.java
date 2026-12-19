package com.dayora.cashflow;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** A savings goal whose money may be spent, so it is not reserved (E22-03). */
@Getter
@Setter
@Entity
@Table(name = "cash_flow_excluded_goals")
public class ExcludedGoal extends UserOwnedEntity {

    @Column(name = "goal_id", nullable = false, updatable = false)
    private UUID goalId;
}
