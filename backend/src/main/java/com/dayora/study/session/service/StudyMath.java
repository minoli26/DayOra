package com.dayora.study.session.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.Set;

/** Pure helpers for study statistics (E11-04). */
public final class StudyMath {

    private StudyMath() {
    }

    public static LocalDate weekStart(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /**
     * Days in a row with some study, counting back from today. If nothing is logged today yet, the streak still
     * counts up to yesterday (the day is not over).
     */
    public static int streak(Set<LocalDate> studied, LocalDate today) {
        LocalDate d = studied.contains(today) ? today : today.minusDays(1);
        int n = 0;
        while (studied.contains(d)) {
            n++;
            d = d.minusDays(1);
        }
        return n;
    }

    /** Average focus rating with one decimal, or null when nothing was rated. */
    public static Double averageFocus(Collection<Short> ratings) {
        double avg = ratings.stream().filter(r -> r != null).mapToInt(Short::intValue).average().orElse(Double.NaN);
        return Double.isNaN(avg) ? null : Math.round(avg * 10) / 10.0;
    }

    /** Actual as a percentage of planned (0 when nothing was planned). */
    public static int completion(long plannedMinutes, long actualMinutes) {
        return plannedMinutes <= 0 ? 0 : (int) Math.round(actualMinutes * 100.0 / plannedMinutes);
    }
}
