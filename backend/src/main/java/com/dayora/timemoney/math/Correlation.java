package com.dayora.timemoney.math;

import org.apache.commons.math3.stat.correlation.PearsonsCorrelation;

/**
 * Pearson correlation between daily busyness and daily spending in one category (E25-02), with its two-sided
 * p-value (Commons Math). A result is only used when there is enough data and it is significant.
 */
public final class Correlation {

    public static final int MIN_DAYS = 28;
    public static final int MIN_SPENDING_DAYS = 8;
    public static final double MAX_P = 0.05;

    private Correlation() {
    }

    public enum Strength { NONE, WEAK, MODERATE, STRONG }

    /**
     * @param usable false when there are too few days, too few days with spending, or p is not below 0.05
     */
    public record Result(double r, double p, int days, int spendingDays, boolean usable, Strength strength) {
    }

    public static Result pearson(double[] busyness, double[] spending) {
        int n = busyness.length;
        if (n != spending.length) {
            throw new IllegalArgumentException("Series differ in length");
        }
        int withSpending = 0;
        for (double s : spending) {
            if (s > 0) {
                withSpending++;
            }
        }
        if (n < 3 || constant(busyness) || constant(spending)) {
            return new Result(0, 1, n, withSpending, false, Strength.NONE);
        }
        double[][] m = new double[n][2];
        for (int i = 0; i < n; i++) {
            m[i][0] = busyness[i];
            m[i][1] = spending[i];
        }
        PearsonsCorrelation pc = new PearsonsCorrelation(m);
        double r = pc.getCorrelationMatrix().getEntry(0, 1);
        double p = pc.getCorrelationPValues().getEntry(0, 1);
        boolean usable = n >= MIN_DAYS && withSpending >= MIN_SPENDING_DAYS && p < MAX_P;
        return new Result(round(r, 3), round(p, 4), n, withSpending, usable, strength(r));
    }

    static Strength strength(double r) {
        double a = Math.abs(r);
        return a >= 0.5 ? Strength.STRONG : a >= 0.3 ? Strength.MODERATE : a >= 0.1 ? Strength.WEAK : Strength.NONE;
    }

    private static boolean constant(double[] v) {
        for (double x : v) {
            if (x != v[0]) {
                return false;
            }
        }
        return true;
    }

    private static double round(double v, int digits) {
        double f = Math.pow(10, digits);
        return Math.round(v * f) / f;
    }
}
