package com.dayora.today.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Ranking of open tasks for "Top priorities" (E20-03). Pure and unit-tested.
 * <pre>score = 100 x (0.6 x urgency + 0.4 x importance)</pre>
 * Urgency is 1 when overdue and falls in a straight line from 0.95 (due now) to 0.1 (due in 14 days or later).
 * Without a deadline it is 0.05.
 */
public final class PriorityMath {

    static final double URGENCY_WEIGHT = 0.6;
    static final double IMPORTANCE_WEIGHT = 0.4;
    static final double HORIZON_DAYS = 14;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private PriorityMath() {
    }

    public static double urgency(Instant dueAt, Instant now) {
        if (dueAt == null) {
            return 0.05;
        }
        if (dueAt.isBefore(now)) {
            return 1;
        }
        double days = Duration.between(now, dueAt).toMinutes() / 1440.0;
        return Math.max(0.1, 0.95 - 0.85 * days / HORIZON_DAYS);
    }

    public static int score(double urgency, double importance) {
        return (int) Math.round(100 * (URGENCY_WEIGHT * urgency
                + IMPORTANCE_WEIGHT * Math.max(0, Math.min(1, importance))));
    }

    /**
     * The moment that counts as the deadline: a day without a time lasts until midnight, so a to-do for today is
     * not overdue at noon.
     */
    public static Instant effectiveDue(Instant dueAt, boolean timed, ZoneId zone) {
        return dueAt == null || timed ? dueAt
                : dueAt.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant();
    }

    /** "Overdue since Mon 14 Dec", "Due today", "Due tomorrow", "Due in 5 days" or "No deadline". */
    public static String dueText(Instant dueAt, boolean timed, Instant now, ZoneId zone) {
        if (dueAt == null) {
            return "No deadline";
        }
        LocalDate due = dueAt.atZone(zone).toLocalDate();
        LocalDate today = now.atZone(zone).toLocalDate();
        long days = ChronoUnit.DAYS.between(today, due);
        if (effectiveDue(dueAt, timed, zone).isBefore(now)) {
            return days == 0 ? "Overdue since earlier today" : "Overdue since " + DAY.format(due);
        }
        return days == 0 ? "Due today" : days == 1 ? "Due tomorrow" : "Due in " + days + " days";
    }
}
