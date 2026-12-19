package com.dayora.cashflow;

import com.dayora.common.domain.Money;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

/**
 * Forecast of everyday spending per day with simple exponential smoothing (E22-04). Pure and unit-tested.
 * Weekdays and weekends are smoothed separately: {@code s = a x spent + (1 - a) x s}, from the oldest day to
 * yesterday, starting with the average of the first two weeks. A higher factor reacts faster to recent days.
 */
public final class SpendingForecast {

    public static final int MIN_DAYS = 28;
    private static final int WARM_UP_DAYS = 14;

    private SpendingForecast() {
    }

    public enum Source { HISTORY, DEFAULT }

    /** @param historyDays how many days of data were available */
    public record Forecast(BigDecimal weekday, BigDecimal weekend, Source source, int historyDays)
            implements java.io.Serializable {

        public BigDecimal on(LocalDate day) {
            return isWeekend(day) ? weekend : weekday;
        }
    }

    /**
     * @param spent everyday spending per day; days without an entry count as zero
     * @param from  first day with data
     * @param to    last complete day (yesterday)
     */
    public static Forecast forecast(Map<LocalDate, BigDecimal> spent, LocalDate from, LocalDate to, double factor,
                                    BigDecimal defaultWeekday, BigDecimal defaultWeekend) {
        int days = from == null || from.isAfter(to) ? 0 : (int) (to.toEpochDay() - from.toEpochDay() + 1);
        if (days < MIN_DAYS) {
            return new Forecast(Money.of(defaultWeekday), Money.of(defaultWeekend), Source.DEFAULT, days);
        }
        return new Forecast(smooth(spent, from, to, factor, false), smooth(spent, from, to, factor, true),
                Source.HISTORY, days);
    }

    private static BigDecimal smooth(Map<LocalDate, BigDecimal> spent, LocalDate from, LocalDate to, double factor,
                                     boolean weekend) {
        LocalDate warmUpEnd = from.plusDays(WARM_UP_DAYS);
        double sum = 0;
        int n = 0;
        for (LocalDate d = from; d.isBefore(warmUpEnd); d = d.plusDays(1)) {
            if (isWeekend(d) == weekend) {
                sum += amount(spent, d);
                n++;
            }
        }
        double s = sum / n;
        for (LocalDate d = warmUpEnd; !d.isAfter(to); d = d.plusDays(1)) {
            if (isWeekend(d) == weekend) {
                s = factor * amount(spent, d) + (1 - factor) * s;
            }
        }
        return Money.of(s);
    }

    private static double amount(Map<LocalDate, BigDecimal> spent, LocalDate d) {
        return spent.getOrDefault(d, BigDecimal.ZERO).doubleValue();
    }

    static boolean isWeekend(LocalDate d) {
        return d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
