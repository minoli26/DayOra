package com.dayora.analytics.math;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;

import java.util.List;

/** E23-01: how unusual is an amount compared with the other expenses of its category? */
public final class Outliers {

    private Outliers() {
    }

    /**
     * @param zScore     standard deviations above the average
     * @param upperLimit third quartile + factor x interquartile range (Tukey's fence)
     */
    public record Score(double zScore, double upperLimit, double average, double median, int samples) {
    }

    /**
     * @param others the category's other amounts, without the one being checked: a single huge expense would
     *               otherwise raise the average and hide itself
     */
    public static Score score(double amount, List<Double> others, double iqrFactor) {
        DescriptiveStatistics s = new DescriptiveStatistics();
        others.forEach(s::addValue);
        double q1 = s.getPercentile(25);
        double q3 = s.getPercentile(75);
        // nearly constant prices (bus fares) have almost no spread; a 10% floor keeps small changes normal
        double spread = Math.max(s.getStandardDeviation(), 0.1 * s.getMean());
        return new Score((amount - s.getMean()) / spread, q3 + iqrFactor * (q3 - q1), s.getMean(),
                s.getPercentile(50), others.size());
    }
}
