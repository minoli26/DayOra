package com.dayora.timemoney.math;

import org.apache.commons.math3.stat.descriptive.rank.Percentile;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Heavy-week warning (E25-04). A coming week is heavy when its busyness is in the top quarter of past weeks and at
 * least 15% above the usual week. "In similar weeks you spent Rs. X more": X is the average spending of past weeks
 * in that top quarter minus the average of the other weeks. Only shown with at least two similar weeks and a
 * difference of at least {@code minExtra}.
 */
public final class HeavyWeek {

    public static final int MIN_PAST_WEEKS = 6;

    private HeavyWeek() {
    }

    public record PastWeek(LocalDate start, double busyness, double spending) {
    }

    /**
     * @param reserve the extra amount rounded up to the next Rs. 100: what the one-tap reserve puts aside
     * @param predicted spending of the week from the regression model; 0 without a model
     */
    public record Warning(LocalDate weekStart, double busyness, double usualBusyness, double threshold,
                          double similarSpending, double otherSpending, double extra, double reserve,
                          int similarWeeks, double predicted) {
    }

    public static Optional<Warning> check(LocalDate weekStart, double busyness, List<PastWeek> past,
                                          Optional<SpendingModel> model, double minExtra) {
        if (past.size() < MIN_PAST_WEEKS) {
            return Optional.empty();
        }
        double[] values = past.stream().mapToDouble(PastWeek::busyness).toArray();
        double threshold = new Percentile().evaluate(values, 75);
        double usual = past.stream().mapToDouble(PastWeek::busyness).average().orElse(0);
        if (busyness < threshold || busyness < usual * 1.15) {
            return Optional.empty();
        }
        List<PastWeek> similar = past.stream().filter(w -> w.busyness() >= threshold).toList();
        List<PastWeek> other = past.stream().filter(w -> w.busyness() < threshold).toList();
        if (similar.size() < 2 || other.isEmpty()) {
            return Optional.empty();
        }
        double sim = similar.stream().mapToDouble(PastWeek::spending).average().orElse(0);
        double oth = other.stream().mapToDouble(PastWeek::spending).average().orElse(0);
        double extra = sim - oth;
        if (extra < minExtra) {
            return Optional.empty();
        }
        double reserve = Math.ceil(extra / 100) * 100;
        return Optional.of(new Warning(weekStart, round(busyness), round(usual), round(threshold), Math.round(sim),
                Math.round(oth), Math.round(extra), reserve, similar.size(),
                model.map(m -> (double) Math.round(m.predict(busyness))).orElse(0d)));
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
