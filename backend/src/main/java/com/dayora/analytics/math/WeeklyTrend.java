package com.dayora.analytics.math;

import com.dayora.common.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** E23-02: compares rolling 7-day windows. */
public final class WeeklyTrend {

    /** A week counts as higher only when it is at least 5% above the one before. */
    private static final BigDecimal STEP = new BigDecimal("1.05");
    private static final BigDecimal FIFTY = BigDecimal.valueOf(50);

    private WeeklyTrend() {
    }

    public record Week(LocalDate from, BigDecimal amount) {
    }

    /**
     * The last {@code count} windows of 7 days ending on {@code lastDay}, oldest first. Weeks that began before
     * {@code firstRecord} are left out: a half-recorded week would look like a rise.
     */
    public static List<Week> weeks(List<Expense> expenses, LocalDate lastDay, int count, LocalDate firstRecord) {
        List<Week> out = new ArrayList<>();
        for (int i = count; i >= 1; i--) {
            LocalDate from = lastDay.minusDays(7L * i - 1);
            LocalDate to = from.plusDays(7);
            if (from.isBefore(firstRecord)) {
                continue;
            }
            BigDecimal sum = expenses.stream().filter(e -> !e.date().isBefore(from) && e.date().isBefore(to))
                    .map(Expense::amount).reduce(Money.ZERO, BigDecimal::add);
            out.add(new Week(from, sum));
        }
        return out;
    }

    /** Length of the rising run that ends with the latest week; 1 means it did not rise. */
    public static int risingWeeks(List<Week> weeks) {
        int run = weeks.isEmpty() ? 0 : 1;
        for (int i = weeks.size() - 1; i > 0; i--) {
            BigDecimal before = weeks.get(i - 1).amount();
            if (before.signum() == 0 || weeks.get(i).amount().compareTo(before.multiply(STEP)) < 0) {
                break;
            }
            run++;
        }
        return run;
    }

    /** Average of the weeks before the latest one, rounded up to Rs. 50: back to normal, not a drastic cut. */
    public static BigDecimal suggestedBudget(List<Week> weeks) {
        List<Week> earlier = weeks.subList(0, weeks.size() - 1);
        BigDecimal sum = earlier.stream().map(Week::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Money.of(sum.divide(BigDecimal.valueOf(earlier.size()), 2, RoundingMode.HALF_UP)
                .divide(FIFTY, 0, RoundingMode.CEILING).multiply(FIFTY));
    }
}
