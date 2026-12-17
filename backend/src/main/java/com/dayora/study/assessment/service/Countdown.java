package com.dayora.study.assessment.service;

import java.time.Duration;
import java.time.Instant;

/** Countdown text and urgency for deadlines and exams (E10-04). */
public final class Countdown {

    private Countdown() {
    }

    public enum Urgency { OVERDUE, CRITICAL, SOON, LATER }

    /** Overdue; under 48 hours = critical; under 7 days = soon; else later. */
    public static Urgency urgency(Instant now, Instant due) {
        Duration left = Duration.between(now, due);
        if (left.isNegative()) {
            return Urgency.OVERDUE;
        }
        if (left.compareTo(Duration.ofHours(48)) < 0) {
            return Urgency.CRITICAL;
        }
        return left.compareTo(Duration.ofDays(7)) < 0 ? Urgency.SOON : Urgency.LATER;
    }

    /** "3 days 4 hours", "5 hours 20 min", "overdue by 2 days". */
    public static String text(Instant now, Instant due) {
        Duration left = Duration.between(now, due);
        boolean overdue = left.isNegative();
        Duration d = left.abs();
        long days = d.toDays();
        long hours = d.toHoursPart();
        long minutes = d.toMinutesPart();
        String body;
        if (days > 0) {
            body = plural(days, "day") + (hours > 0 ? " " + plural(hours, "hour") : "");
        } else if (hours > 0) {
            body = plural(hours, "hour") + (minutes > 0 ? " " + minutes + " min" : "");
        } else {
            body = minutes + " min";
        }
        return overdue ? "overdue by " + body : body;
    }

    /** Percentage of subtasks done, 0 when there are none. */
    public static int percent(long done, long total) {
        return total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
    }

    private static String plural(long n, String unit) {
        return n + " " + unit + (n == 1 ? "" : "s");
    }
}
