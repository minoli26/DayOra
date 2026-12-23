package com.dayora.study.planner.engine;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Deadline risk (E24-06): is there enough free time left before the deadline for the work that is not planned yet?
 * <pre>
 * usable = min(free minutes before the deadline x 0.5, daily maximum x days left)
 * risk   = unplanned minutes / usable        (0 = fine, 1 = needs every usable minute, more = will not fit)
 * </pre>
 * Only half of the free waking time counts as usable for study: people also eat, travel, rest and meet others.
 */
public final class DeadlineRisk {

    public static final double USABLE_SHARE = 0.5;

    private DeadlineRisk() {
    }

    public enum Level { LOW, MEDIUM, HIGH }

    public record Result(int unplannedMinutes, int freeMinutes, int usableMinutes, double risk, Level level,
                         int extraBlocks) {
    }

    public static Result of(StudyItem item, List<GreedyScheduler.Slot> free, int maxMinutesPerDay,
                            int blockMinutes, Instant now) {
        long freeMinutes = 0;
        for (GreedyScheduler.Slot s : free) {
            Instant a = s.start().isBefore(now) ? now : s.start();
            Instant b = s.end().isAfter(item.deadline()) ? item.deadline() : s.end();
            if (b.isAfter(a)) {
                freeMinutes += Duration.between(a, b).toMinutes();
            }
        }
        double days = Math.max(0, Duration.between(now, item.deadline()).toMinutes() / 1440.0);
        int usable = (int) Math.min(freeMinutes * USABLE_SHARE, Math.ceil(days) * maxMinutesPerDay);
        int need = item.unplannedMinutes();
        double risk = need == 0 ? 0 : usable <= 0 ? 9.99 : Math.min(9.99, (double) need / usable);
        risk = Math.round(risk * 100) / 100.0;
        Level level = risk >= 0.8 ? Level.HIGH : risk >= 0.5 ? Level.MEDIUM : Level.LOW;
        int extra = need == 0 ? 0 : (int) Math.ceil((double) need / blockMinutes);
        return new Result(need, (int) freeMinutes, usable, risk, level, extra);
    }
}
