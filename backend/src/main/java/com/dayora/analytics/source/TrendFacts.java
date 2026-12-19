package com.dayora.analytics.source;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.analytics.math.WeeklyTrend;
import com.dayora.analytics.math.WeeklyTrend.Week;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** E23-02: weekly totals per top-level category, ending yesterday because today is not over yet. */
@Component
public class TrendFacts implements FactSource {

    private final SpendingHistory history;
    private final AppClock clock;

    public TrendFacts(SpendingHistory history, AppClock clock) {
        this.history = history;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "TREND";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.ANALYTICS);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        int weeks = Params.whole(params, "weeks", 6);
        return facts(history.last(userId, (weeks + 2) * 7), clock.today(), weeks);
    }

    static List<Fact> facts(List<Expense> expenses, LocalDate today, int count) {
        if (expenses.isEmpty()) {
            return List.of();
        }
        LocalDate first = expenses.stream().map(Expense::date).min(LocalDate::compareTo).orElseThrow();
        List<Fact> out = new ArrayList<>();
        expenses.stream().collect(Collectors.groupingBy(Expense::topId)).forEach((id, list) -> {
            List<Week> weeks = WeeklyTrend.weeks(list, today.minusDays(1), count, first);
            int rising = WeeklyTrend.risingWeeks(weeks);
            if (rising < 2) {
                return;
            }
            BigDecimal from = weeks.get(weeks.size() - rising).amount();
            BigDecimal last = weeks.get(weeks.size() - 1).amount();
            Map<String, Object> v = new HashMap<>();
            v.put("categoryId", id.toString());
            v.put("name", list.get(0).topCategory());
            v.put("risingWeeks", rising);
            v.put("firstWeek", from);
            v.put("lastWeek", last);
            v.put("increase", last.subtract(from));
            v.put("increasePercent", Money.percent(last.subtract(from), from));
            v.put("suggestedBudget", WeeklyTrend.suggestedBudget(weeks));
            v.put("path", weeks.subList(weeks.size() - rising, weeks.size()).stream()
                    .map(w -> Money.rs(w.amount())).collect(Collectors.joining(", then ")));
            v.put("weeks", weeks);
            // the windows move every day, so the month identifies the trend
            out.add(new Fact(id + ":" + today.withDayOfMonth(1), v));
        });
        return out;
    }
}
