package com.dayora.cashflow;

import com.dayora.cashflow.BalanceProjection.Shortage;
import com.dayora.cashflow.CashFlowService.Overview;
import com.dayora.cashflow.CashFlowService.SafeToSpendDto;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One fact per income period: does the projected balance stay above zero? (E22-06) */
@Component
public class CashFlowFacts implements FactSource {

    private final CashFlowService cashFlow;
    private final AppClock clock;

    public CashFlowFacts(CashFlowService cashFlow, AppClock clock) {
        this.cashFlow = cashFlow;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "CASHFLOW";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TRANSACTION, Trigger.BILL, Trigger.SAVINGS, Trigger.DAILY);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        Overview o = cashFlow.overview(userId);
        // A new user often records expenses before any income: a balance of zero or less without bills means that the
        // income is missing, not that the money runs out
        if (o.shortage() == null || o.safeToSpend().balance().signum() <= 0 && o.bills().isEmpty()) {
            return List.of();
        }
        return List.of(fact(o, clock.today()));
    }

    static Fact fact(Overview o, LocalDate today) {
        SafeToSpendDto s = o.safeToSpend();
        Shortage shortage = o.shortage();
        // five weekdays and two weekend days
        BigDecimal week = o.forecast().weekday().multiply(BigDecimal.valueOf(5))
                .add(o.forecast().weekend().multiply(BigDecimal.TWO));
        Map<String, Object> v = new HashMap<>();
        v.put("shortBy", shortage.shortBy());
        v.put("shortDate", shortage.date());
        v.put("daysUntil", shortage.date().toEpochDay() - today.toEpochDay());
        v.put("dailyLimit", shortage.dailyLimit());
        v.put("untilDate", s.nextIncome());
        v.put("balance", s.balance());
        v.put("bills", s.fixedPayments());
        v.put("usualDaily", Money.of(week.divide(BigDecimal.valueOf(7), 2, RoundingMode.HALF_UP)));
        // an assumed income date moves every day, so the month identifies the period
        return new Fact(s.assumed() ? today.withDayOfMonth(1).toString() : s.nextIncome().toString(), v);
    }
}
