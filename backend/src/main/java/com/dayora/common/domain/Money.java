package com.dayora.common.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Helpers for money values. All amounts are BigDecimal with 2 decimals (LKR cents). */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    /** Formats an amount the way users read it, e.g. {@code Rs. 12,000}. */
    public static String rs(BigDecimal amount) {
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(java.util.Locale.US);
        f.setMaximumFractionDigits(0);
        return "Rs. " + f.format(nz(amount).setScale(0, RoundingMode.HALF_UP));
    }

    /** Percentage part / whole * 100 with one decimal; 0 when whole is zero. */
    public static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return nz(part).multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }
}
