package com.dayora.study.planner.service;

import com.dayora.common.spi.TodaySmartSource;
import com.dayora.common.time.AppClock;
import com.dayora.study.planner.domain.PlanBlock;
import com.dayora.study.planner.engine.DeadlineRisk;
import com.dayora.study.planner.repository.PlanBlockRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Today card: the next planned study block, or a deadline at risk (E24-06). */
@Component
class StudyPlanCard implements TodaySmartSource {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ENGLISH);

    private final PlanBlockRepository blocks;
    private final PlannerService planner;
    private final AppClock clock;

    StudyPlanCard(PlanBlockRepository blocks, PlannerService planner, AppClock clock) {
        this.blocks = blocks;
        this.planner = planner;
        this.clock = clock;
    }

    @Override
    public int order() {
        return 35;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SmartCard> cards(UUID userId) {
        List<PlanBlock> upcoming = blocks.findByUserIdAndEndAtAfterOrderByStartAt(userId, clock.now());
        if (upcoming.isEmpty() && !planner.usesPlanner(userId)) {
            return List.of();
        }
        var risky = planner.risks(userId).stream().filter(r -> r.result().level() == DeadlineRisk.Level.HIGH)
                .max(Comparator.comparingDouble(r -> r.result().risk()));
        if (risky.isPresent()) {
            var r = risky.get();
            return List.of(new SmartCard("study-risk", "Deadline at risk", r.item().title(),
                    "About " + Math.round(r.result().unplannedMinutes() / 60.0) + " h of work is not planned and only "
                            + Math.round(r.result().usableMinutes() / 60.0) + " h of free time is left before it is due.",
                    Tone.DANGER, "/planner"));
        }
        return upcoming.stream().filter(b -> b.getStatus() == PlanBlock.Status.ACCEPTED).findFirst()
                .map(b -> List.of(new SmartCard("study-plan", "Next study block",
                        TIME.format(b.getStartAt().atZone(clock.zone())),
                        b.getTitle() + " for " + b.minutes() + " minutes, chosen by your study planner.",
                        Tone.GOOD, "/planner")))
                .orElseGet(() -> upcoming.stream().anyMatch(b -> b.getStatus() == PlanBlock.Status.PROPOSED)
                        ? List.of(new SmartCard("study-plan", "Study plan ready", "Review it",
                        "Your planner proposed study blocks. Accept them to add them to your calendar.",
                        Tone.NEUTRAL, "/planner"))
                        : List.of());
    }
}
