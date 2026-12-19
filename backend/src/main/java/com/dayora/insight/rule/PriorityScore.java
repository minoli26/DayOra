package com.dayora.insight.rule;

import com.dayora.common.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Ranks tasks, deadlines and bills in one list (E21-10). Pure and unit-tested.
 * <pre>score = 100 x (0.5 x urgency + 0.35 x importance + 0.15 x cost share)</pre>
 * Cost share is the price divided by the current balance, at most 1 (also 1 when there is no money left).
 */
public final class PriorityScore {

    private PriorityScore() {
    }

    public static double costShare(BigDecimal cost, BigDecimal balance) {
        if (cost == null || cost.signum() <= 0) {
            return 0;
        }
        if (balance.compareTo(cost) <= 0) {
            return 1;
        }
        return cost.divide(balance, 4, RoundingMode.HALF_UP).doubleValue();
    }

    public static int score(double urgency, double importance, double costShare) {
        return (int) Math.round(100 * (0.5 * urgency + 0.35 * importance + 0.15 * costShare));
    }

    /** "Costs Rs. 12,000, 40% of your balance"; empty when it costs nothing. */
    public static String costText(BigDecimal cost, BigDecimal balance) {
        if (cost == null || cost.signum() <= 0) {
            return "";
        }
        if (balance.compareTo(cost) < 0) {
            return "Costs " + Money.rs(cost) + ", more than you have now";
        }
        return "Costs " + Money.rs(cost) + ", " + Math.round(costShare(cost, balance) * 100) + "% of your balance";
    }
}
