package com.dayora.timemoney.math;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BusynessScoreTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 2);

    @Test
    void emptyDayIsZeroAndFullDayOfClassesIsForty() {
        assertThat(BusynessScore.score(new DayLoad(DAY, 0, 0, 0, 0, 0))).isZero();
        assertThat(BusynessScore.score(new DayLoad(DAY, 8 * 60, 0, 0, 0, 0))).isEqualTo(40);
    }

    @Test
    void followsTheDocumentedFormula() {
        // S = 4/8 = 0.5, W = 4/8 = 0.5, D = (1 + 0.5)/2 = 0.75, L = 1/2 = 0.5
        BusynessScore.Parts p = BusynessScore.of(new DayLoad(DAY, 240, 240, 1, 1, 60));
        assertThat(p.scheduled()).isEqualTo(0.5);
        assertThat(p.work()).isEqualTo(0.5);
        assertThat(p.deadlines()).isEqualTo(0.75);
        assertThat(p.late()).isEqualTo(0.5);
        assertThat(p.score()).isEqualTo((int) Math.round(100 * (0.40 * 0.5 + 0.20 * 0.5 + 0.25 * 0.75 + 0.15 * 0.5)));
    }

    @Test
    void neverAboveOneHundred() {
        assertThat(BusynessScore.score(new DayLoad(DAY, 900, 600, 5, 5, 300))).isEqualTo(100);
    }
}
