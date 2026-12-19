package com.dayora.insight.source;

import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetDto;
import com.dayora.finance.budget.service.BudgetMath;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.insight.RuleFixtures;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.InsightRule;
import com.dayora.insight.rule.FactSource.Fact;
import com.dayora.insight.rule.RuleEvaluator;
import com.dayora.insight.rule.RuleEvaluator.Match;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** One test per rule of V24, with the facts built by the real fact sources (E21-02, E21-04 .. E21-06). */
class InsightRulesTest {

    private static final Map<String, InsightRule> RULES = RuleFixtures.load("V24__insights.sql");
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);

    private static Optional<Match> check(String code, Map<String, Object> facts) {
        return RuleEvaluator.evaluate(RULES.get(code), new Fact("k", facts));
    }

    private static Map<String, Object> weekly(int available, int spent, LocalDate today) {
        BudgetMath.Progress p = BudgetMath.progress(BigDecimal.valueOf(available), BigDecimal.ZERO,
                BigDecimal.valueOf(spent));
        return BudgetFacts.values(new BudgetDto(UUID.randomUUID(), UUID.randomUUID(), "Food", "x", "#fff",
                Budget.Period.WEEKLY, BigDecimal.valueOf(available), false, true, MONDAY, MONDAY.plusDays(6),
                BigDecimal.ZERO, p.available(), p.spent(), p.remaining(), p.percentUsed(), p.status(), List.of()), today);
    }

    @Test
    void budgetPaceRecommendsADailyLimit() {
        Match m = check("BUDGET_PACE", weekly(7000, 6000, MONDAY.plusDays(3))).orElseThrow();
        assertThat(m.severity()).isEqualTo(Severity.WARNING);
        assertThat(m.title()).isEqualTo("Food budget is 86% used");
        // Thursday to Sunday = 4 days for the last Rs. 1,000
        assertThat(m.message()).startsWith("You have Rs. 1,000 left for 4 days. Keep to Rs. 250 a day");
        assertThat(m.reason()).isEqualTo("You spent Rs. 6,000 of Rs. 7,000 and the budget runs until Sun 27 Dec.");

        assertThat(check("BUDGET_PACE", weekly(7000, 5000, MONDAY.plusDays(3)))).isEmpty();
        // last day: nothing left to plan
        assertThat(check("BUDGET_PACE", weekly(7000, 6000, MONDAY.plusDays(6)))).isEmpty();
        assertThat(check("BUDGET_PACE", weekly(7000, 7001, MONDAY.plusDays(3)))).isEmpty();
    }

    @Test
    void budgetOverSuggestsALowerLimitToRecover() {
        Match m = check("BUDGET_OVER", weekly(7000, 7500, MONDAY.plusDays(4))).orElseThrow();
        assertThat(m.title()).isEqualTo("Food budget is Rs. 500 over");
        assertThat(m.message()).contains("3 days left").contains("Keep to Rs. 500 a day, half of your usual Rs. 1,000");
        assertThat(m.severity()).isEqualTo(Severity.WARNING);
        assertThat(check("BUDGET_OVER", weekly(7000, 9000, MONDAY.plusDays(4))).orElseThrow().severity())
                .isEqualTo(Severity.CRITICAL);
        assertThat(check("BUDGET_OVER", weekly(7000, 6999, MONDAY.plusDays(4)))).isEmpty();
    }

    private static Map<String, Object> bill(int amount, int daysUntilDue, int balance, int reservedOther, boolean own) {
        UUID id = UUID.randomUUID();
        Map<UUID, BigDecimal> reserved = new HashMap<>();
        if (reservedOther > 0) {
            reserved.put(UUID.randomUUID(), BigDecimal.valueOf(reservedOther));
        }
        if (own) {
            reserved.put(id, BigDecimal.valueOf(amount));
        }
        return BillFacts.values(new BillDto(id, UUID.randomUUID(), "Boarding fee", RecurringItem.Direction.EXPENSE,
                RecurringItem.AmountType.FIXED, MONDAY.plusDays(daysUntilDue), BigDecimal.valueOf(amount), "PENDING",
                false, daysUntilDue, null, "x", "#fff"), BigDecimal.valueOf(balance), reserved);
    }

    @Test
    void paymentReserveLooksAtTheMoneyThatIsNotReservedYet() {
        // Rs. 15,000 would cover the fee, but Rs. 5,000 of it is reserved for another bill
        Match m = check("PAYMENT_RESERVE", bill(12_000, 5, 15_000, 5_000, false)).orElseThrow();
        assertThat(m.title()).isEqualTo("Keep Rs. 12,000 ready for Boarding fee");
        assertThat(m.message()).contains("due on Sat 26 Dec").contains("Rs. 2,000 short");
        assertThat(m.severity()).isEqualTo(Severity.WARNING);
        assertThat(check("PAYMENT_RESERVE", bill(12_000, 1, 100, 0, false)).orElseThrow().severity())
                .isEqualTo(Severity.CRITICAL);

        assertThat(check("PAYMENT_RESERVE", bill(12_000, 5, 15_000, 0, false))).isEmpty();
        assertThat(check("PAYMENT_RESERVE", bill(12_000, 8, 100, 0, false))).isEmpty();
        assertThat(check("PAYMENT_RESERVE", bill(12_000, 5, 100, 0, true))).isEmpty();
    }

    @Test
    void deadlineLoadWarnsFromThreeDeadlines() {
        Map<String, Object> facts = new HashMap<>(Map.of("count", 3, "days", 7, "firstTitle", "Lab 4",
                "firstDue", MONDAY, "titles", "Lab 4, Essay, Quiz"));
        Match m = check("DEADLINE_LOAD", facts).orElseThrow();
        assertThat(m.title()).isEqualTo("3 deadlines in the next 7 days");
        assertThat(m.message()).startsWith("Start with \"Lab 4\", due Mon 21 Dec.");
        facts.put("count", 6);
        assertThat(check("DEADLINE_LOAD", facts).orElseThrow().severity()).isEqualTo(Severity.CRITICAL);
        facts.put("count", 2);
        assertThat(check("DEADLINE_LOAD", facts)).isEmpty();
    }
}
