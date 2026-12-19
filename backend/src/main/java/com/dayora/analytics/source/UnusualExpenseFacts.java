package com.dayora.analytics.source;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.analytics.math.Outliers;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * E23-01: the latest expenses, each scored against the history of its category. Also checked right after a change,
 * because a typing mistake is easiest to fix straight away.
 */
@Component
public class UnusualExpenseFacts implements FactSource {

    private final SpendingHistory history;
    private final AppClock clock;

    public UnusualExpenseFacts(SpendingHistory history, AppClock clock) {
        this.history = history;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "UNUSUAL_EXPENSE";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TRANSACTION, Trigger.ANALYTICS);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        return facts(history.last(userId, Params.whole(params, "historyDays", 180)), clock.today(), params);
    }

    static List<Fact> facts(List<Expense> expenses, LocalDate today, Map<String, Object> params) {
        int minSamples = Params.whole(params, "minSamples", 8);
        LocalDate recent = today.minusDays(Params.whole(params, "days", 7));
        Map<UUID, List<Expense>> byCategory = group(expenses, Expense::categoryId);
        Map<UUID, List<Expense>> byTop = group(expenses, Expense::topId);
        List<Fact> out = new ArrayList<>();
        for (Expense e : expenses) {
            if (e.date().isBefore(recent)) {
                continue;
            }
            List<Double> others = others(byCategory.get(e.categoryId()), e);
            if (others.size() < minSamples) {
                others = others(byTop.get(e.topId()), e);
            }
            if (others.size() < minSamples) {
                continue;
            }
            Outliers.Score s = Outliers.score(e.amount().doubleValue(), others, Params.number(params, "iqrFactor", 1.5));
            Map<String, Object> v = new HashMap<>();
            v.put("transactionId", e.id().toString());
            v.put("name", e.label().isBlank() ? e.category() : e.label());
            v.put("category", e.category());
            v.put("amount", e.amount());
            v.put("date", e.date());
            v.put("zScore", BigDecimal.valueOf(s.zScore()).setScale(1, RoundingMode.HALF_UP));
            v.put("upperLimit", Money.of(s.upperLimit()));
            v.put("average", Money.of(s.average()));
            v.put("median", Money.of(s.median()));
            v.put("samples", s.samples());
            out.add(new Fact(e.id().toString(), v));
        }
        return out;
    }

    private static Map<UUID, List<Expense>> group(List<Expense> list, Function<Expense, UUID> by) {
        return list.stream().collect(Collectors.groupingBy(by));
    }

    private static List<Double> others(List<Expense> list, Expense e) {
        return list.stream().filter(o -> !o.id().equals(e.id())).map(o -> o.amount().doubleValue()).toList();
    }
}
