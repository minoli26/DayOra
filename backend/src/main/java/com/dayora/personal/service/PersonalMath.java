package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.NavigableSet;
import java.util.TreeSet;

/** Pure helpers for routines and habits (E17-03, E17-04). */
public final class PersonalMath {

    private PersonalMath() {
    }

    public record Streaks(int current, int best) {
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

    /** Scheduled days in [from, to] (inclusive). */
    public static int scheduledDays(int mask, LocalDate from, LocalDate to) {
        int n = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (onDay(mask, d)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Current streak = consecutive days ending today, or ending yesterday when today is not checked yet (so the
     * streak is not "lost" in the morning). Best = longest run ever.
     */
    public static Streaks streaks(Collection<LocalDate> checkins, LocalDate today) {
        NavigableSet<LocalDate> set = new TreeSet<>(checkins);
        set.removeIf(d -> d.isAfter(today));
        int best = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate d : set) {
            run = prev != null && prev.plusDays(1).equals(d) ? run + 1 : 1;
            best = Math.max(best, run);
            prev = d;
        }
        LocalDate cursor = set.contains(today) ? today : today.minusDays(1);
        int current = 0;
        while (set.contains(cursor)) {
            current++;
            cursor = cursor.minusDays(1);
        }
        return new Streaks(current, best);
    }

    public static int percent(long part, long whole) {
        return whole <= 0 ? 0 : (int) Math.round(part * 100.0 / whole);
    }
}
