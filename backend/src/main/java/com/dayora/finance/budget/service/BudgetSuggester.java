package com.dayora.finance.budget.service;

import com.dayora.common.domain.Money;
import org.apache.commons.math3.stat.regression.SimpleRegression;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Suggested realistic budget from the last 3 full months (E03-05).
 * <pre>
 *   average = mean(m1, m2, m3)               (oldest to newest)
 *   trend   = slope of a least-squares line through (1, m1), (2, m2), (3, m3)   [Apache Commons Math]
 *   monthly = max(average + trend, average * 0.9)   rounded up to the next Rs. 100
 *   weekly  = monthly * 12 / 52                      rounded up to the next Rs. 50
 * </pre>
 * Adding one month of trend keeps a rising category realistic; the 90 % floor stops a falling trend from
 * producing a budget that is too tight to keep.
 */
public final class BudgetSuggester {

    private BudgetSuggester() {
    }

    public record Suggestion(BigDecimal monthly, BigDecimal weekly, BigDecimal average, BigDecimal trendPerMonth,
                             String explanation) {
    }

    public static Suggestion suggest(List<BigDecimal> monthlyTotals) {
        if (monthlyTotals.isEmpty()) {
            throw new IllegalArgumentException("need at least one month");
        }
        double[] values = monthlyTotals.stream().mapToDouble(BigDecimal::doubleValue).toArray();
        double average = java.util.Arrays.stream(values).average().orElse(0);
        double slope = 0;
        if (values.length >= 2) {
            SimpleRegression regression = new SimpleRegression();
            for (int i = 0; i < values.length; i++) {
                regression.addData(i + 1, values[i]);
            }
            slope = regression.getSlope();
        }
        double raw = Math.max(average + slope, average * 0.9);
        BigDecimal monthly = roundUp(raw, 100);
        BigDecimal weekly = roundUp(monthly.doubleValue() * 12 / 52, 50);

        String months = String.join(", ", monthlyTotals.stream().map(BudgetSuggester::rs).toList());
        String trendText;
        if (Math.abs(slope) < 1) {
            trendText = "Spending is stable.";
        } else if (slope > 0) {
            trendText = "Spending is rising by about " + rs(BigDecimal.valueOf(slope))
                    + " per month, so the trend was added.";
        } else {
            trendText = "Spending is falling by about " + rs(BigDecimal.valueOf(-slope))
                    + " per month, so the budget was lowered (but not below 90% of the average).";
        }
        String explanation = "Average of the last " + values.length + " months (" + months + ") is "
                + rs(BigDecimal.valueOf(average)) + ". " + trendText + " Suggested: " + rs(monthly)
                + " per month (" + rs(weekly) + " per week).";
        return new Suggestion(monthly, weekly, Money.of(average), Money.of(slope), explanation);
    }

    static BigDecimal roundUp(double value, int step) {
        if (value <= 0) {
            return Money.ZERO;
        }
        BigDecimal steps = BigDecimal.valueOf(value).divide(BigDecimal.valueOf(step), 0, RoundingMode.CEILING);
        return Money.of(steps.multiply(BigDecimal.valueOf(step)));
    }

    static String rs(BigDecimal amount) {
        return Money.rs(amount);
    }
}
