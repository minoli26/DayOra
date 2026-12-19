package com.dayora.insight.source;

import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetDto;
import com.dayora.finance.budget.service.BudgetService;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Facts about every active budget in its current week or month (E21-04). */
@Component
public class BudgetFacts implements FactSource {

    private final BudgetService budgets;
    private final AppClock clock;

    public BudgetFacts(BudgetService budgets, AppClock clock) {
        this.budgets = budgets;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "BUDGET";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TRANSACTION, Trigger.BUDGET, Trigger.DAILY);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        return budgets.list(userId).stream().filter(BudgetDto::active)
                .map(b -> new Fact(b.id() + ":" + b.periodStart(), values(b, clock.today()))).toList();
    }

    /**
     * {@code daysLeft} includes today. {@code dailyLimit} spreads what is left over those days;
     * {@code recoveryLimit} is half of the usual daily amount, for budgets that are already exceeded.
     */
    static Map<String, Object> values(BudgetDto b, LocalDate today) {
        long length = ChronoUnit.DAYS.between(b.periodStart(), b.periodEnd()) + 1;
        long daysLeft = Math.max(0, ChronoUnit.DAYS.between(today, b.periodEnd()) + 1);
        BigDecimal normal = b.available().divide(BigDecimal.valueOf(Math.max(1, length)), 2, RoundingMode.DOWN);
        Map<String, Object> v = new HashMap<>();
        v.put("budgetId", b.id().toString());
        v.put("name", b.categoryId() == null ? (b.period().name().equals("WEEKLY") ? "Weekly" : "Monthly")
                : b.categoryName());
        v.put("period", b.period().name());
        v.put("periodEnd", b.periodEnd());
        v.put("available", b.available());
        v.put("spent", b.spent());
        v.put("remaining", b.remaining());
        v.put("over", Money.of(b.remaining().negate().max(BigDecimal.ZERO)));
        v.put("percentUsed", b.percentUsed());
        v.put("daysLeft", daysLeft);
        v.put("dailyLimit", b.remaining().signum() <= 0 || daysLeft == 0 ? Money.ZERO
                : b.remaining().divide(BigDecimal.valueOf(daysLeft), 2, RoundingMode.DOWN));
        v.put("normalDaily", normal);
        v.put("recoveryLimit", normal.divide(BigDecimal.valueOf(2), 2, RoundingMode.DOWN));
        return v;
    }
}
