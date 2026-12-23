package com.dayora.timemoney.math;

/**
 * Daily busyness score 0-100 (E25-01). Pure and unit-tested; used for past and future days alike.
 * <pre>
 * B = 100 x (0.40 S + 0.20 W + 0.25 D + 0.15 L)
 *   S  scheduled = scheduled hours / 8, at most 1
 *   W  work      = shift hours / 8, at most 1
 *   D  deadlines = (due today + 0.5 x due in the next 2 days) / 2, at most 1
 *   L  late      = hours after 22:00 or before 06:00 / 2, at most 1
 * </pre>
 * A full day of classes with nothing else is 40; adding a shift, a deadline and a late evening makes it 100.
 */
public final class BusynessScore {

    private BusynessScore() {
    }

    public record Parts(double scheduled, double work, double deadlines, double late, int score) {
    }

    public static Parts of(DayLoad d) {
        double s = clamp(d.scheduledMinutes() / 60.0 / 8);
        double w = clamp(d.shiftMinutes() / 60.0 / 8);
        double dl = clamp((d.deadlinesToday() + 0.5 * d.deadlinesSoon()) / 2.0);
        double l = clamp(d.lateMinutes() / 60.0 / 2);
        int score = (int) Math.round(100 * (0.40 * s + 0.20 * w + 0.25 * dl + 0.15 * l));
        return new Parts(round(s), round(w), round(dl), round(l), score);
    }

    public static int score(DayLoad d) {
        return of(d).score();
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
