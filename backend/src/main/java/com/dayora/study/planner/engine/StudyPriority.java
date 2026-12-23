package com.dayora.study.planner.engine;

import java.time.Duration;
import java.time.Instant;

/**
 * Priority score of a study item (E24-01). Pure, deterministic and unit-tested.
 * <pre>
 * P = 100 x (0.40 U + 0.25 W + 0.20 E + 0.15 D)
 *   U  urgency    = 1 - daysLeft / 21, between 0 and 1 (overdue = 1)
 *   W  weight     = grade weight / 50, at most 1 (a 50% final counts fully)
 *   E  effort     = remaining hours / 20, at most 1
 *   D  difficulty = (difficulty - 1) / 4
 * </pre>
 * Urgency weighs most because a near deadline cannot wait; weight and effort decide among items due together.
 * The score is computed again every time a plan is made, so it follows changes to any of its inputs.
 */
public final class StudyPriority {

    public static final double URGENCY = 0.40;
    public static final double WEIGHT = 0.25;
    public static final double EFFORT = 0.20;
    public static final double DIFFICULTY = 0.15;
    static final double HORIZON_DAYS = 21;

    private StudyPriority() {
    }

    /** The parts of the score, so the planner can show why an item comes first. */
    public record Breakdown(double urgency, double weight, double effort, double difficulty, double score,
                            double daysLeft) {
    }

    public static Breakdown of(StudyItem item, Instant now) {
        double daysLeft = Duration.between(now, item.deadline()).toMinutes() / 1440.0;
        double u = clamp(1 - daysLeft / HORIZON_DAYS);
        double w = clamp(item.weight() / 50.0);
        double e = clamp(item.remainingMinutes() / 60.0 / 20.0);
        double d = clamp((item.difficulty() - 1) / 4.0);
        double score = 100 * (URGENCY * u + WEIGHT * w + EFFORT * e + DIFFICULTY * d);
        return new Breakdown(round(u), round(w), round(e), round(d), Math.round(score * 10) / 10.0,
                Math.round(daysLeft * 10) / 10.0);
    }

    public static double score(StudyItem item, Instant now) {
        return of(item, now).score();
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
