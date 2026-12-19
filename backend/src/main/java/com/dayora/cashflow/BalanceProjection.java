package com.dayora.cashflow;

import com.dayora.cashflow.SpendingForecast.Forecast;
import com.dayora.common.domain.Money;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Projects the balance day by day until the next income and finds a shortage (E22-05, E22-06). Pure. */
public final class BalanceProjection {

    private BalanceProjection() {
    }

    public record Point(LocalDate date, BigDecimal balance) implements Serializable {
    }

    /**
     * @param date       first day the balance drops below zero
     * @param shortBy    how much is missing on that day
     * @param dailyLimit everyday spending per day, from today, that keeps the balance at zero or above;
     *                   zero when the bills alone cost too much
     */
    public record Shortage(LocalDate date, BigDecimal shortBy, BigDecimal dailyLimit) implements Serializable {
    }

    /**
     * Balance at the end of each day from today to the day before {@code until}.
     *
     * @param bills      unpaid bills by due day; overdue ones must be filed under today
     * @param spentToday already part of {@code balance}, so today only the rest of a usual day is added
     */
    public static List<Point> project(BigDecimal balance, LocalDate today, LocalDate until,
                                      Map<LocalDate, BigDecimal> bills, Forecast forecast, BigDecimal spentToday) {
        List<Point> out = new ArrayList<>();
        BigDecimal b = balance;
        for (LocalDate d = today; d.isBefore(until) || d.equals(today); d = d.plusDays(1)) {
            BigDecimal everyday = d.equals(today) ? forecast.on(d).subtract(spentToday).max(BigDecimal.ZERO)
                    : forecast.on(d);
            b = b.subtract(bills.getOrDefault(d, BigDecimal.ZERO)).subtract(everyday);
            out.add(new Point(d, Money.of(b)));
        }
        return out;
    }

    /** Null when the projected balance never drops below zero. */
    public static Shortage shortage(List<Point> projection, BigDecimal balance, LocalDate today,
                                    Map<LocalDate, BigDecimal> bills) {
        Point first = projection.stream().filter(p -> p.balance().signum() < 0).findFirst().orElse(null);
        if (first == null) {
            return null;
        }
        // the tightest day decides: (balance - bills up to that day) / days up to that day
        BigDecimal limit = null;
        BigDecimal left = balance;
        for (Point p : projection) {
            left = left.subtract(bills.getOrDefault(p.date(), BigDecimal.ZERO));
            long days = p.date().toEpochDay() - today.toEpochDay() + 1;
            BigDecimal perDay = left.divide(BigDecimal.valueOf(days), 2, RoundingMode.DOWN);
            limit = limit == null ? perDay : limit.min(perDay);
        }
        return new Shortage(first.date(), first.balance().negate(), Money.of(limit.max(BigDecimal.ZERO)));
    }
}
