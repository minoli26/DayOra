package com.dayora.study.flashcard.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Sm2Test {

    private static final Sm2.State NEW = new Sm2.State(new BigDecimal("2.50"), 0, 0);

    @Test
    void goodEveryTimeGives1_6_15_38() {
        Sm2.State s = NEW;
        List<Integer> intervals = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            s = Sm2.next(s, 4);
            intervals.add(s.intervalDays());
        }
        assertThat(intervals).containsExactly(1, 6, 15, 38);
        assertThat(s.easeFactor()).isEqualByComparingTo("2.50");
        assertThat(s.repetitions()).isEqualTo(4);
    }

    @Test
    void againResetsAndLowersEase() {
        Sm2.State s = Sm2.next(new Sm2.State(new BigDecimal("2.50"), 15, 3), 0);
        assertThat(s.intervalDays()).isEqualTo(1);
        assertThat(s.repetitions()).isZero();
        assertThat(s.easeFactor()).isEqualByComparingTo("1.70");
        assertThat(Sm2.next(new Sm2.State(new BigDecimal("1.40"), 1, 0), 0).easeFactor()).isEqualByComparingTo("1.30");
    }

    @Test
    void easyAndHardAdjustEase() {
        Sm2.State base = new Sm2.State(new BigDecimal("2.50"), 6, 2);
        Sm2.State easy = Sm2.next(base, 5);
        assertThat(easy.easeFactor()).isEqualByComparingTo("2.60");
        assertThat(easy.intervalDays()).isEqualTo(15);
        assertThat(Sm2.next(base, 3).easeFactor()).isEqualByComparingTo("2.36");
    }

    @Test
    void rejectsInvalidQuality() {
        assertThatThrownBy(() -> Sm2.next(NEW, 6)).isInstanceOf(IllegalArgumentException.class);
    }
}
