package com.dayora.demo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Everything a {@link SeedContributor} needs to create realistic demo data for one user (E00-11).
 *
 * @param userId     the demo user
 * @param today      the "current" date of the demo
 * @param zone       app time zone
 * @param random     seeded random generator, so the demo looks the same every time it is reset
 * @param busyWeeks  Mondays of exam / deadline weeks. Spending and study patterns change in these weeks.
 * @param historyStart first day that gets history (about four months back)
 */
public record SeedContext(UUID userId, LocalDate today, ZoneId zone, Random random, List<LocalDate> busyWeeks,
                          LocalDate historyStart) {

    public static SeedContext create(UUID userId, LocalDate today, ZoneId zone, long seed) {
        LocalDate thisMonday = monday(today);
        List<LocalDate> busy = List.of(thisMonday.minusWeeks(9), thisMonday.minusWeeks(3), thisMonday.plusWeeks(2));
        return new SeedContext(userId, today, zone, new Random(seed), busy,
                today.minusMonths(4).withDayOfMonth(1));
    }

    public static LocalDate monday(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** True when the day falls in an exam or deadline week. */
    public boolean isBusy(LocalDate day) {
        return busyWeeks.contains(monday(day));
    }

    public boolean chance(double probability) {
        return random.nextDouble() < probability;
    }

    /** Random whole number between min and max (inclusive), rounded to the nearest step. */
    public int between(int min, int max, int step) {
        int value = min + random.nextInt(max - min + 1);
        return Math.max(step, Math.round((float) value / step) * step);
    }
}
