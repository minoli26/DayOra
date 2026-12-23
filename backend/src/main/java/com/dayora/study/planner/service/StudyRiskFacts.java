package com.dayora.study.planner.service;

import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import com.dayora.study.planner.engine.StudyItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Deadline risk for the insight engine (E24-06): one fact per assignment or exam due within {@code days}, with the
 * hours still needed and the free hours left. The rule DEADLINE_RISK decides when it becomes a warning.
 */
@Component
public class StudyRiskFacts implements FactSource {

    private final PlannerService planner;
    private final AppClock clock;

    public StudyRiskFacts(PlannerService planner, AppClock clock) {
        this.planner = planner;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "STUDY_RISK";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TASK, Trigger.CALENDAR, Trigger.DAILY);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        int days = ((Number) params.getOrDefault("days", 21)).intValue();
        Instant now = clock.now();
        Instant until = now.plus(Duration.ofDays(days));
        return planner.risks(userId).stream().filter(r -> r.item().deadline().isBefore(until)).map(r -> {
            StudyItem i = r.item();
            Map<String, Object> v = new HashMap<>();
            v.put("title", i.title());
            v.put("kind", i.kind().name());
            v.put("risk", BigDecimal.valueOf(r.result().risk()));
            v.put("neededHours", hours(r.result().unplannedMinutes()));
            v.put("freeHours", hours(r.result().usableMinutes()));
            v.put("plannedHours", hours(r.plannedMinutes()));
            v.put("effortHours", BigDecimal.valueOf(i.effortHours()).setScale(1, RoundingMode.HALF_UP));
            v.put("progress", i.progress());
            v.put("extraBlocks", r.result().extraBlocks());
            v.put("dueDate", clock.toLocalDate(i.deadline()));
            v.put("daysLeft", Math.max(0, Duration.between(now, i.deadline()).toDays()));
            return new Fact(i.id() + ":" + clock.toLocalDate(i.deadline()), v);
        }).toList();
    }

    private static BigDecimal hours(int minutes) {
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP);
    }
}
