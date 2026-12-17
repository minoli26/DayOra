package com.dayora.study.progress.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GpaMathTest {

    private static GpaMath.Graded g(String points, int credits) {
        return new GpaMath.Graded(new BigDecimal(points), BigDecimal.valueOf(credits));
    }

    @Test
    void creditWeightedGpa() {
        // (4.0*3 + 3.3*4 + 2.0*2) / 9 = 29.2 / 9 = 3.24
        assertThat(GpaMath.gpa(List.of(g("4.0", 3), g("3.3", 4), g("2.0", 2)))).isEqualByComparingTo("3.24");
        assertThat(GpaMath.gpa(List.of())).isNull();
    }

    @Test
    void lettersFromMarks() {
        var scale = GpaMath.DEFAULT_SCALE;
        assertThat(GpaMath.letterFor(new BigDecimal("86"), scale).orElseThrow().letter()).isEqualTo("A+");
        assertThat(GpaMath.letterFor(new BigDecimal("75"), scale).orElseThrow().letter()).isEqualTo("A");
        assertThat(GpaMath.letterFor(new BigDecimal("69.9"), scale).orElseThrow().letter()).isEqualTo("B+");
        assertThat(GpaMath.letterFor(new BigDecimal("12"), scale).orElseThrow().letter()).isEqualTo("E");
        assertThat(GpaMath.byLetter("b-", scale).orElseThrow().points()).isEqualByComparingTo("2.7");
    }

    @Test
    void weightedAverageAndTrend() {
        var scores = List.of(new GpaMath.Weighted(new BigDecimal("70"), new BigDecimal("20")),
                new GpaMath.Weighted(new BigDecimal("85"), new BigDecimal("30")));
        assertThat(GpaMath.weightedAverage(scores)).isEqualByComparingTo("79.0");
        assertThat(GpaMath.weightedAverage(List.of())).isNull();
        assertThat(GpaMath.trend(List.of(new BigDecimal("70"), new BigDecimal("85")))).isEqualTo("UP");
        assertThat(GpaMath.trend(List.of(new BigDecimal("70"), new BigDecimal("71")))).isEqualTo("FLAT");
        assertThat(GpaMath.trend(List.of(new BigDecimal("80"), new BigDecimal("60")))).isEqualTo("DOWN");
        assertThat(GpaMath.trend(List.of(new BigDecimal("80")))).isNull();
    }

    @Test
    void requiredGradeForTarget() {
        // 9 credits done at 3.0; target 3.4 over 9 + 6 credits -> (3.4*15 - 27) / 6 = 4.0
        BigDecimal req = GpaMath.requiredPoints(new BigDecimal("3.4"), List.of(g("3.0", 9)), BigDecimal.valueOf(6));
        assertThat(req).isEqualByComparingTo("4.00");
        assertThat(GpaMath.lowestLetterAtLeast(req, GpaMath.DEFAULT_SCALE).orElseThrow().letter()).isEqualTo("A");
        assertThat(GpaMath.lowestLetterAtLeast(new BigDecimal("3.1"), GpaMath.DEFAULT_SCALE).orElseThrow().letter())
                .isEqualTo("B+");
        assertThat(GpaMath.requiredPoints(new BigDecimal("3"), List.of(), BigDecimal.ZERO)).isNull();
    }
}
