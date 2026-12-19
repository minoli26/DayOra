package com.dayora.analytics.source;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.analytics.math.TimePatterns;
import com.dayora.common.domain.Money;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** E23-03: the time slot in which most expenses of a category happen. */
@Component
public class TimePatternFacts implements FactSource {

    /** "Most lunches happen in the afternoon" is no insight. */
    private static final Pattern NAMES_A_TIME = Pattern.compile("(?i)\\b(breakfast|lunch|dinner|tea)\\b.*");

    private final SpendingHistory history;

    public TimePatternFacts(SpendingHistory history) {
        this.history = history;
    }

    @Override
    public String name() {
        return "TIME_PATTERN";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.ANALYTICS);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        int days = Params.whole(params, "days", 90);
        return facts(history.last(userId, days), days, Params.number(params, "minShare", 0.5));
    }

    static List<Fact> facts(List<Expense> expenses, int days, double minShare) {
        List<Fact> out = new ArrayList<>();
        expenses.stream().collect(Collectors.groupingBy(Expense::categoryId)).forEach((id, list) -> {
            String name = list.get(0).category();
            if (NAMES_A_TIME.matcher(name).find()) {
                return;
            }
            var others = expenses.stream().filter(e -> !e.categoryId().equals(id)).map(Expense::at).toList();
            TimePatterns.strongest(list.stream().map(Expense::at).toList(), others, minShare).ifPresent(p -> {
                Map<String, Object> v = new HashMap<>();
                v.put("categoryId", id.toString());
                v.put("name", name);
                v.put("when", p.slot().text());
                v.put("count", p.count());
                v.put("total", p.total());
                v.put("days", days);
                v.put("sharePercent", percent(p.share()));
                v.put("expectedPercent", percent(p.expected()));
                v.put("chance", p.pValue());
                v.put("average", Money.of(list.stream().mapToDouble(e -> e.amount().doubleValue()).average().orElse(0)));
                out.add(new Fact(id + ":" + p.slot().key(), v));
            });
        });
        return out;
    }

    private static BigDecimal percent(double share) {
        return BigDecimal.valueOf(share * 100).setScale(0, RoundingMode.HALF_UP);
    }
}
