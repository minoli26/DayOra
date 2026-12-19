package com.dayora.insight.source;

import com.dayora.calendar.model.SourceType;
import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import com.dayora.today.service.Commitment;
import com.dayora.today.service.CommitmentCollector;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** One fact about the deadlines of the next N days: assignments, exams and work tasks (E21-06). */
@Component
public class DeadlineFacts implements FactSource {

    private static final Set<SourceType> DEADLINES = Set.of(SourceType.ASSIGNMENT, SourceType.EXAM,
            SourceType.WORK_TASK);

    private final CommitmentCollector collector;
    private final AppClock clock;

    public DeadlineFacts(CommitmentCollector collector, AppClock clock) {
        this.collector = collector;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "DEADLINES";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.TASK, Trigger.CALENDAR, Trigger.DAILY);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        int days = ((Number) params.getOrDefault("days", 7)).intValue();
        Instant now = clock.now();
        Instant until = now.plusSeconds(days * 86_400L);
        List<Commitment> due = collector.open(userId, days).stream().filter(c -> DEADLINES.contains(c.type()))
                .filter(c -> c.dueAt() != null && !c.dueAt().isBefore(now) && c.dueAt().isBefore(until))
                .sorted(Comparator.comparing(Commitment::dueAt)).toList();
        if (due.isEmpty()) {
            return List.of();
        }
        Map<String, Object> v = new HashMap<>();
        v.put("count", due.size());
        v.put("days", days);
        v.put("firstTitle", due.getFirst().title());
        v.put("firstDue", clock.toLocalDate(due.getFirst().dueAt()));
        v.put("titles", due.stream().limit(5).map(Commitment::title).collect(Collectors.joining(", "))
                + (due.size() > 5 ? " and " + (due.size() - 5) + " more" : ""));
        // one warning a week, not one a day
        return List.of(new Fact(clock.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString(), v));
    }
}
