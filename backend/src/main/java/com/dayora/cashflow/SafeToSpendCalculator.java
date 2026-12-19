package com.dayora.cashflow;

import com.dayora.common.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * The safe-to-spend formula (E22-01). Pure and unit-tested.
 * <pre>(balance - fixed payments before the next income - savings - buffer) / days to the next income</pre>
 * The result is rounded down to whole cents and never negative; a negative amount is reported as the shortfall.
 */
public final class SafeToSpendCalculator {

    /** Used when the user has neither a recurring income nor a payday. */
    public static final int DEFAULT_DAYS = 30;

    private SafeToSpendCalculator() {
    }

    /**
     * @param assumed true when no income date is known and {@link #DEFAULT_DAYS} days were used
     */
    public record Horizon(LocalDate until, int days, boolean assumed) {
    }

    public record Result(BigDecimal available, BigDecimal perDay, BigDecimal shortfall) {
    }

    /** Days including today, up to the day before the income. Income expected today still needs one day. */
    public static Horizon horizon(LocalDate today, LocalDate nextIncome) {
        if (nextIncome == null || nextIncome.isBefore(today)) {
            return new Horizon(today.plusDays(DEFAULT_DAYS), DEFAULT_DAYS, true);
        }
        return new Horizon(nextIncome, (int) Math.max(1, ChronoUnit.DAYS.between(today, nextIncome)), false);
    }

    public static Result calculate(BigDecimal balance, BigDecimal fixedPayments, BigDecimal savings,
                                   BigDecimal buffer, int days) {
        if (days < 1) {
            throw new IllegalArgumentException("days must be at least 1");
        }
        BigDecimal available = Money.of(balance.subtract(fixedPayments).subtract(savings).subtract(buffer));
        if (available.signum() <= 0) {
            return new Result(available, Money.ZERO, Money.of(available.negate()));
        }
        return new Result(available, available.divide(BigDecimal.valueOf(days), 2, RoundingMode.DOWN), Money.ZERO);
    }
}
