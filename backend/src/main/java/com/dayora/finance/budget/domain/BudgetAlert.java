package com.dayora.finance.budget.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Records that a threshold (50 / 80 / 100 %) has already alerted for a budget period (E03-03). */
@Getter
@Setter
@Entity
@Table(name = "budget_alerts")
public class BudgetAlert extends UserOwnedEntity {

    @Column(name = "budget_id", nullable = false)
    private UUID budgetId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(nullable = false)
    private short threshold;
}
