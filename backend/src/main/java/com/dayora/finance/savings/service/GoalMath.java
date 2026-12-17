package com.dayora.finance.savings.service;

import com.dayora.common.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * On-track status of a savings goal (E05-03). Deterministic and unit-tested.
 * <ul>
 *     <li>months left = days until the deadline / 30.44, rounded up, at least 1</li>
 *     <li>required per month = remaining / months left</li>
 *     <li>expected so far = target x (days elapsed / total days) - a straight line from start to deadline</li>
 *     <li>ACHIEVED when saved >= target; BEHIND when saved < expected so far (or the deadline passed);
 *         otherwise ON_TRACK</li>
 * </ul>
 */
public final class GoalMath {

    private static final double DAYS_PER_MONTH = 30.44;

    private GoalMath() {
    }

    public enum Status { ON_TRACK, BEHIND, ACHIEVED }

    public record Progress(BigDecimal saved, BigDecimal remaining, BigDecimal percent, int monthsLeft,
                           BigDecimal requiredPerMonth, BigDecimal expectedByNow, Status status) {
    }

    public static Progress progress(BigDecimal target, BigDecimal saved, LocalDate start, LocalDate deadline,
                                    LocalDate today) {
        BigDecimal s = Money.of(saved);
        BigDecimal remaining = target.subtract(s).max(BigDecimal.ZERO);
        BigDecimal percent = Money.percent(s, target).min(BigDecimal.valueOf(100));
        long daysLeft = ChronoUnit.DAYS.between(today, deadline);
        int monthsLeft = daysLeft <= 0 ? 0 : (int) Math.max(1, Math.ceil(daysLeft / DAYS_PER_MONTH));
        BigDecimal required = monthsLeft == 0 ? Money.of(remaining)
                : remaining.divide(BigDecimal.valueOf(monthsLeft), 2, RoundingMode.CEILING);

        long total = Math.max(1, ChronoUnit.DAYS.between(start, deadline));
        long elapsed = Math.min(total, Math.max(0, ChronoUnit.DAYS.between(start, today)));
        BigDecimal expected = target.multiply(BigDecimal.valueOf(elapsed))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);

        Status status;
        if (s.compareTo(target) >= 0) {
            status = Status.ACHIEVED;
        } else if (daysLeft < 0 || s.compareTo(expected) < 0) {
            status = Status.BEHIND;
        } else {
            status = Status.ON_TRACK;
        }
        return new Progress(s, Money.of(remaining), percent, monthsLeft, Money.of(required), expected, status);
    }
}
