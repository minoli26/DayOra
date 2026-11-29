package com.dayora.finance.budget.repository;

import com.dayora.finance.budget.domain.BudgetAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BudgetAlertRepository extends JpaRepository<BudgetAlert, UUID> {

    List<BudgetAlert> findByBudgetIdAndPeriodStart(UUID budgetId, LocalDate periodStart);

    /** @return 1 if the alert was recorded now, 0 if it was already sent for this period (race-safe). */
    @Modifying
    @Query(value = """
            insert into budget_alerts (id, user_id, budget_id, period_start, threshold)
            values (gen_random_uuid(), :userId, :budgetId, :periodStart, :threshold)
            on conflict (budget_id, period_start, threshold) do nothing
            """, nativeQuery = true)
    int recordIfAbsent(UUID userId, UUID budgetId, LocalDate periodStart, short threshold);
}
