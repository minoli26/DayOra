package com.dayora.timemoney.math;

import org.apache.commons.math3.stat.regression.SimpleRegression;

import java.util.List;
import java.util.Optional;

/**
 * Weekly spending predicted from the week's average busyness (E25-03): ordinary least squares,
 * {@code spending = a + b x busyness}. Evaluated on hold-out weeks: the model is fitted on the older weeks and its
 * mean absolute error on the latest weeks is compared with simply predicting the average.
 */
public final class SpendingModel {

    public static final int MIN_WEEKS = 6;
    public static final int HOLD_OUT = 4;

    private final double intercept;
    private final double slope;
    private final double r2;
    private final int weeks;

    private SpendingModel(double intercept, double slope, double r2, int weeks) {
        this.intercept = intercept;
        this.slope = slope;
        this.r2 = r2;
        this.weeks = weeks;
    }

    /** One complete past week. */
    public record Week(double busyness, double spending) {
    }

    /**
     * @param mae          mean absolute error of the model on the hold-out weeks
     * @param baselineMae  the same for "always predict the training average"
     */
    public record Evaluation(int trainWeeks, int testWeeks, double mae, double baselineMae, boolean beatsBaseline) {
    }

    /** Empty when there are fewer than {@link #MIN_WEEKS} weeks or busyness never changed. */
    public static Optional<SpendingModel> fit(List<Week> weeks) {
        if (weeks.size() < MIN_WEEKS) {
            return Optional.empty();
        }
        SimpleRegression reg = new SimpleRegression(true);
        weeks.forEach(w -> reg.addData(w.busyness(), w.spending()));
        if (Double.isNaN(reg.getSlope())) {
            return Optional.empty();
        }
        return Optional.of(new SpendingModel(reg.getIntercept(), reg.getSlope(),
                Double.isNaN(reg.getRSquare()) ? 0 : reg.getRSquare(), weeks.size()));
    }

    /** Fits on all but the last {@link #HOLD_OUT} weeks and measures the error on those. */
    public static Optional<Evaluation> evaluate(List<Week> weeks) {
        if (weeks.size() < MIN_WEEKS + HOLD_OUT) {
            return Optional.empty();
        }
        List<Week> train = weeks.subList(0, weeks.size() - HOLD_OUT);
        List<Week> test = weeks.subList(weeks.size() - HOLD_OUT, weeks.size());
        Optional<SpendingModel> model = fit(train);
        if (model.isEmpty()) {
            return Optional.empty();
        }
        double mean = train.stream().mapToDouble(Week::spending).average().orElse(0);
        double mae = test.stream().mapToDouble(w -> Math.abs(model.get().predict(w.busyness()) - w.spending()))
                .average().orElse(0);
        double base = test.stream().mapToDouble(w -> Math.abs(mean - w.spending())).average().orElse(0);
        return Optional.of(new Evaluation(train.size(), test.size(), Math.round(mae), Math.round(base), mae < base));
    }

    public double predict(double busyness) {
        return Math.max(0, intercept + slope * busyness);
    }

    public double intercept() {
        return intercept;
    }

    /** Extra spending per busyness point. */
    public double slope() {
        return slope;
    }

    public double r2() {
        return r2;
    }

    public int weeks() {
        return weeks;
    }
}
