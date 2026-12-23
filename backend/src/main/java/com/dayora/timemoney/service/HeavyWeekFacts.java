package com.dayora.timemoney.service;

import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import com.dayora.timemoney.math.HeavyWeek;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Coming heavy weeks for the insight rule HEAVY_WEEK (E25-04); one fact per week. */
@Component
class HeavyWeekFacts implements FactSource {

    private final TimeMoneyService service;

    HeavyWeekFacts(TimeMoneyService service) {
        this.service = service;
    }

    @Override
    public String name() {
        return "HEAVY_WEEK";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TASK, Trigger.CALENDAR, Trigger.DAILY, Trigger.ANALYTICS);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        return service.heavyWeeks(userId).stream().map(h -> {
            HeavyWeek.Warning w = h.warning();
            Map<String, Object> v = new HashMap<>();
            v.put("weekStart", w.weekStart());
            v.put("weekEnd", h.weekEnd());
            v.put("busyness", BigDecimal.valueOf(Math.round(w.busyness())));
            v.put("usualBusyness", BigDecimal.valueOf(Math.round(w.usualBusyness())));
            v.put("extra", BigDecimal.valueOf(w.extra()));
            v.put("reserve", BigDecimal.valueOf(w.reserve()));
            v.put("similarSpending", BigDecimal.valueOf(w.similarSpending()));
            v.put("otherSpending", BigDecimal.valueOf(w.otherSpending()));
            v.put("similarWeeks", w.similarWeeks());
            v.put("tip", h.tips().getFirst());
            v.put("reserved", h.reserved() != null && h.reserved().compareTo(BigDecimal.valueOf(w.reserve())) >= 0);
            return new Fact(w.weekStart().toString(), v);
        }).toList();
    }
}
