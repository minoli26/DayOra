package com.dayora.study.progress.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Pure GPA maths (E14-01 .. E14-03). */
public final class GpaMath {

    private GpaMath() {
    }

    public record Band(String letter, BigDecimal minMark, BigDecimal points) {
    }

    public record Graded(BigDecimal points, BigDecimal credits) {
    }

    public record Weighted(BigDecimal percent, BigDecimal weight) {
    }

    /** Default scale (common in Sri Lankan universities): A+ / A 4.0 ... E 0. */
    public static final List<Band> DEFAULT_SCALE = List.of(
            band("A+", 85, "4.0"), band("A", 75, "4.0"), band("A-", 70, "3.7"), band("B+", 65, "3.3"),
            band("B", 60, "3.0"), band("B-", 55, "2.7"), band("C+", 50, "2.3"), band("C", 45, "2.0"),
            band("C-", 40, "1.7"), band("D+", 35, "1.3"), band("D", 30, "1.0"), band("E", 0, "0.0"));

    private static Band band(String letter, int min, String points) {
        return new Band(letter, BigDecimal.valueOf(min), new BigDecimal(points));
    }

    /** Credit-weighted GPA with two decimals; null when no credits are graded. */
    public static BigDecimal gpa(List<Graded> grades) {
        BigDecimal credits = grades.stream().map(Graded::credits).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (credits.signum() == 0) {
            return null;
        }
        BigDecimal quality = grades.stream().map(g -> g.points().multiply(g.credits()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return quality.divide(credits, 2, RoundingMode.HALF_UP);
    }

    /** The highest band whose minimum mark the mark reaches. */
    public static Optional<Band> letterFor(BigDecimal mark, List<Band> scale) {
        if (mark == null) {
            return Optional.empty();
        }
        return scale.stream().sorted(Comparator.comparing(Band::minMark).reversed())
                .filter(b -> mark.compareTo(b.minMark()) >= 0).findFirst();
    }

    public static Optional<Band> byLetter(String letter, List<Band> scale) {
        return scale.stream().filter(b -> b.letter().equalsIgnoreCase(letter)).findFirst();
    }

    /** Weighted average of graded work, scaled to the graded weight (one decimal); null when nothing is graded. */
    public static BigDecimal weightedAverage(List<Weighted> scores) {
        BigDecimal weight = scores.stream().map(Weighted::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (scores.isEmpty()) {
            return null;
        }
        if (weight.signum() == 0) {
            BigDecimal sum = scores.stream().map(Weighted::percent).reduce(BigDecimal.ZERO, BigDecimal::add);
            return sum.divide(BigDecimal.valueOf(scores.size()), 1, RoundingMode.HALF_UP);
        }
        BigDecimal total = scores.stream().map(s -> s.percent().multiply(s.weight()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(weight, 1, RoundingMode.HALF_UP);
    }

    /** UP / DOWN when the latest score differs from the earlier average by 3+ points, else FLAT. */
    public static String trend(List<BigDecimal> percents) {
        if (percents.size() < 2) {
            return null;
        }
        BigDecimal last = percents.get(percents.size() - 1);
        BigDecimal before = percents.subList(0, percents.size() - 1).stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(percents.size() - 1), 2, RoundingMode.HALF_UP);
        int cmp = last.subtract(before).abs().compareTo(BigDecimal.valueOf(3));
        if (cmp < 0) {
            return "FLAT";
        }
        return last.compareTo(before) > 0 ? "UP" : "DOWN";
    }

    /**
     * Average grade points needed over the remaining credits to reach a target cumulative GPA:
     * (target x (done + remaining) - quality points so far) / remaining. Null when nothing remains.
     */
    public static BigDecimal requiredPoints(BigDecimal target, List<Graded> done, BigDecimal remainingCredits) {
        if (remainingCredits == null || remainingCredits.signum() <= 0) {
            return null;
        }
        BigDecimal doneCredits = done.stream().map(Graded::credits).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal quality = done.stream().map(g -> g.points().multiply(g.credits())).reduce(BigDecimal.ZERO,
                BigDecimal::add);
        return target.multiply(doneCredits.add(remainingCredits)).subtract(quality)
                .divide(remainingCredits, 2, RoundingMode.HALF_UP);
    }

    /** The lowest letter whose points are at least the required points. */
    public static Optional<Band> lowestLetterAtLeast(BigDecimal points, List<Band> scale) {
        return scale.stream().filter(b -> b.points().compareTo(points) >= 0)
                .min(Comparator.comparing(Band::points).thenComparing(Band::minMark));
    }
}
