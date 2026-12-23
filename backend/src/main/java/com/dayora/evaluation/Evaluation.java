package com.dayora.evaluation;

import com.dayora.analytics.math.Outliers;
import com.dayora.cashflow.SpendingForecast;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * E30-05 the evaluation methods, kept free of the database so they can be tested: a rolling-origin backtest of the
 * daily spending forecast against two naive baselines, and precision / recall of the unusual-expense rule with
 * injected anomalies.
 */
public final class Evaluation {

    private Evaluation() {
    }

    /** Mean absolute error of each method over the test days. */
    public record Backtest(int testDays, double forecastMae, double meanBaselineMae, double lastWeekBaselineMae) {
        public boolean beatsBaselines() {
            return forecastMae < meanBaselineMae && forecastMae < lastWeekBaselineMae;
        }
    }

    /**
     * For every test day t, the forecast only sees the days before t (rolling origin, no look-ahead). Baselines: the
     * average of the 28 days before t, and the same weekday one week before.
     */
    public static Backtest backtest(Map<LocalDate, BigDecimal> spent, LocalDate first, LocalDate last, int testDays,
                                    double factor) {
        double f = 0;
        double m = 0;
        double w = 0;
        int n = 0;
        for (LocalDate t = last.minusDays(testDays - 1L); !t.isAfter(last); t = t.plusDays(1)) {
            LocalDate train = t.minusDays(1);
            if (train.toEpochDay() - first.toEpochDay() + 1 < SpendingForecast.MIN_DAYS) {
                continue;
            }
            Map<LocalDate, BigDecimal> seen = new TreeMap<>(spent);
            LocalDate day = t;
            seen.keySet().removeIf(d -> !d.isBefore(day));
            var fc = SpendingForecast.forecast(seen, first, train, factor, BigDecimal.ZERO, BigDecimal.ZERO);
            double actual = amount(spent, t);
            double mean = 0;
            for (int i = 1; i <= 28; i++) {
                mean += amount(spent, t.minusDays(i));
            }
            mean /= 28;
            f += Math.abs(fc.on(t).doubleValue() - actual);
            m += Math.abs(mean - actual);
            w += Math.abs(amount(spent, t.minusWeeks(1)) - actual);
            n++;
        }
        return n == 0 ? new Backtest(0, Double.NaN, Double.NaN, Double.NaN)
                : new Backtest(n, f / n, m / n, w / n);
    }

    private static double amount(Map<LocalDate, BigDecimal> spent, LocalDate d) {
        BigDecimal v = spent.get(d);
        return v == null ? 0 : v.doubleValue();
    }

    /** The UNUSUAL_EXPENSE rule with its default parameters (V26). */
    public static boolean flagged(double amount, List<Double> others) {
        if (others.size() < 8) {
            return false;
        }
        Outliers.Score s = Outliers.score(amount, others, 1.5);
        return s.zScore() >= 3 && amount > s.upperLimit() && amount >= 500;
    }

    /**
     * @param injected     synthetic anomalies (multiple × median of the category) that were flagged / tested
     * @param realFlagged  real expenses flagged when checked against the rest of their category; these are counted as
     *                     false positives, although some may be genuinely unusual
     */
    public record Detection(double multiple, int injected, int caught, int real, int realFlagged) {
        public double recall() {
            return injected == 0 ? Double.NaN : (double) caught / injected;
        }

        public double precision() {
            return caught + realFlagged == 0 ? Double.NaN : (double) caught / (caught + realFlagged);
        }

        public double falsePositiveRate() {
            return real == 0 ? Double.NaN : (double) realFlagged / real;
        }
    }

    /** @param categories amounts per category; categories with fewer than 9 expenses are skipped */
    public static Detection detection(List<List<Double>> categories, double multiple) {
        int injected = 0;
        int caught = 0;
        int real = 0;
        int realFlagged = 0;
        for (List<Double> amounts : categories) {
            if (amounts.size() < 9) {
                continue;
            }
            for (int i = 0; i < amounts.size(); i++) {
                List<Double> others = new ArrayList<>(amounts);
                double a = others.remove(i);
                real++;
                if (flagged(a, others)) {
                    realFlagged++;
                }
            }
            List<Double> sorted = amounts.stream().sorted().toList();
            double median = sorted.get(sorted.size() / 2);
            double anomaly = Math.max(500, median * multiple);
            injected++;
            if (flagged(anomaly, amounts)) {
                caught++;
            }
        }
        return new Detection(multiple, injected, caught, real, realFlagged);
    }

    static boolean weekend(LocalDate d) {
        return d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
