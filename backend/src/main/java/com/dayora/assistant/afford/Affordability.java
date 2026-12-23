package com.dayora.assistant.afford;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * E27-04 "Can I afford it?", decided by arithmetic, never by the model. {@code available} is what is left until the
 * next income after bills, savings and the buffer (safe-to-spend). The verdict:
 * <ul>
 *   <li>YES: the purchase fits and the daily limit stays at 60% or more of what it was</li>
 *   <li>TIGHT: it fits, but the days until the next income get much tighter</li>
 *   <li>NO: it costs more than is free; the rest would come from savings or bill money</li>
 * </ul>
 */
public final class Affordability {

    public enum Verdict { YES, TIGHT, NO }

    /**
     * @param newPerDay  daily limit after buying it (0 when it does not fit)
     * @param shortfall  how much is missing (0 when it fits)
     * @param goalDelayDays days the nearest savings goal moves back when the shortfall is taken from it; null without a goal
     */
    public record Result(Verdict verdict, BigDecimal amount, BigDecimal available, int days, BigDecimal perDay,
                         BigDecimal newPerDay, BigDecimal shortfall, String goalName, Integer goalDelayDays) {
    }

    private Affordability() {
    }

    /** @param goalPerDay what the nearest goal needs per day to stay on plan; null or 0 without a goal */
    public static Result check(BigDecimal amount, BigDecimal available, int days, BigDecimal perDay, String goalName,
                               BigDecimal goalPerDay) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        int d = Math.max(1, days);
        BigDecimal free = available == null ? BigDecimal.ZERO : available.max(BigDecimal.ZERO);
        BigDecimal left = free.subtract(amount);
        if (left.signum() < 0) {
            BigDecimal shortfall = left.negate().setScale(2, RoundingMode.HALF_UP);
            Integer delay = goalPerDay == null || goalPerDay.signum() <= 0 ? null
                    : shortfall.divide(goalPerDay, 0, RoundingMode.CEILING).intValue();
            return new Result(Verdict.NO, amount, free, d, perDay, BigDecimal.ZERO.setScale(2), shortfall,
                    delay == null ? null : goalName, delay);
        }
        BigDecimal newPerDay = left.divide(BigDecimal.valueOf(d), 2, RoundingMode.DOWN);
        boolean tight = perDay != null && perDay.signum() > 0
                && newPerDay.compareTo(perDay.multiply(new BigDecimal("0.6"))) < 0;
        return new Result(tight ? Verdict.TIGHT : Verdict.YES, amount, free, d, perDay, newPerDay,
                BigDecimal.ZERO.setScale(2), null, null);
    }
}
