package com.dayora.work.time.service;

import com.dayora.common.exception.BadRequestException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Pure helpers for recurring shifts and time overlaps (E16-02, E16-05). */
public final class ShiftMath {

    private ShiftMath() {
    }

    /** ISO weekdays (1 = Monday .. 7 = Sunday) to a bit mask. */
    public static short mask(Collection<Integer> days) {
        if (days == null || days.isEmpty()) {
            throw new BadRequestException("NO_DAYS", "Pick at least one day.");
        }
        int mask = 0;
        for (Integer d : days) {
            if (d == null || d < 1 || d > 7) {
                throw new BadRequestException("BAD_DAY", "Days are 1 (Monday) to 7 (Sunday).");
            }
            mask |= 1 << (d - 1);
        }
        return (short) mask;
    }

    public static List<Integer> days(int mask) {
        List<Integer> out = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            if ((mask & (1 << (d - 1))) != 0) {
                out.add(d);
            }
        }
        return out;
    }

    public static boolean onDay(int mask, LocalDate date) {
        return (mask & (1 << (date.getDayOfWeek().getValue() - 1))) != 0;
    }

    /** Dates in [from, to] (inclusive) on which the shift happens. */
    public static List<LocalDate> occurrences(int mask, LocalDate shiftFrom, LocalDate shiftTo, LocalDate from, LocalDate to) {
        List<LocalDate> out = new ArrayList<>();
        LocalDate start = from.isBefore(shiftFrom) ? shiftFrom : from;
        LocalDate end = shiftTo != null && shiftTo.isBefore(to) ? shiftTo : to;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (onDay(mask, d)) {
                out.add(d);
            }
        }
        return out;
    }

    public static long minutes(LocalTime start, LocalTime end) {
        return Duration.between(start, end).toMinutes();
    }

    public static long minutesPerWeek(int mask, LocalTime start, LocalTime end) {
        return Integer.bitCount(mask) * minutes(start, end);
    }

    /** Minutes shared by [a1, a2) and [b1, b2). */
    public static long overlapMinutes(Instant a1, Instant a2, Instant b1, Instant b2) {
        Instant s = a1.isAfter(b1) ? a1 : b1;
        Instant e = a2.isBefore(b2) ? a2 : b2;
        return e.isAfter(s) ? Duration.between(s, e).toMinutes() : 0;
    }

    /** Signed difference of actual vs estimate in percent, or null without an estimate. */
    public static Integer variancePercent(Integer estimate, long actual) {
        if (estimate == null || estimate <= 0) {
            return null;
        }
        return (int) Math.round((actual - estimate) * 100.0 / estimate);
    }

    /** Share of the weekly limit used, rounded. */
    public static int percentOfLimit(long minutes, int limitHours) {
        return (int) Math.round(minutes * 100.0 / (limitHours * 60.0));
    }
}
