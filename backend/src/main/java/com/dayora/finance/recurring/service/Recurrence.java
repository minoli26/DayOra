package com.dayora.finance.recurring.service;

import com.dayora.finance.recurring.domain.RecurringItem;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Pure date logic for recurring items (unit-tested). */
public final class Recurrence {

    private Recurrence() {
    }

    /** All due dates of the item inside [from, to] (inclusive), respecting its start and end dates. */
    public static List<LocalDate> occurrences(RecurringItem item, LocalDate from, LocalDate to) {
        LocalDate start = item.getStartDate().isAfter(from) ? item.getStartDate() : from;
        LocalDate end = item.getEndDate() != null && item.getEndDate().isBefore(to) ? item.getEndDate() : to;
        List<LocalDate> dates = new ArrayList<>();
        if (end.isBefore(start)) {
            return dates;
        }
        switch (item.getFrequency()) {
            case WEEKLY -> {
                LocalDate d = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(item.getDueDay())));
                for (; !d.isAfter(end); d = d.plusWeeks(1)) {
                    dates.add(d);
                }
            }
            case MONTHLY -> {
                for (YearMonth m = YearMonth.from(start); !m.atDay(1).isAfter(end); m = m.plusMonths(1)) {
                    addIfInside(dates, clamp(m, item.getDueDay()), start, end);
                }
            }
            case YEARLY -> {
                int month = item.getDueMonth() == null ? item.getStartDate().getMonthValue() : item.getDueMonth();
                for (int y = start.getYear(); y <= end.getYear(); y++) {
                    addIfInside(dates, clamp(YearMonth.of(y, month), item.getDueDay()), start, end);
                }
            }
        }
        return dates;
    }

    /** The week, month or year a due date belongs to. A recurring item has one bill per period. */
    static String period(RecurringItem.Frequency frequency, LocalDate due) {
        return switch (frequency) {
            case WEEKLY -> due.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
            case MONTHLY -> YearMonth.from(due).toString();
            case YEARLY -> String.valueOf(due.getYear());
        };
    }

    /** Next due date on or after {@code day}, or null if the item has ended. */
    public static LocalDate next(RecurringItem item, LocalDate day) {
        List<LocalDate> list = occurrences(item, day, day.plusYears(1).plusDays(1));
        return list.isEmpty() ? null : list.get(0);
    }

    /** Day {@code day} of the month, or the last day when the month is shorter (e.g. 31 -> 28 Feb). */
    static LocalDate clamp(YearMonth month, int day) {
        return month.atDay(Math.min(day, month.lengthOfMonth()));
    }

    private static void addIfInside(List<LocalDate> dates, LocalDate d, LocalDate start, LocalDate end) {
        if (!d.isBefore(start) && !d.isAfter(end)) {
            dates.add(d);
        }
    }
}
