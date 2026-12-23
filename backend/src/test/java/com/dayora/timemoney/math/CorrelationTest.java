package com.dayora.timemoney.math;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationTest {

    @Test
    void strongLinkWithEnoughDaysIsUsable() {
        Random rnd = new Random(1);
        double[] b = new double[60];
        double[] s = new double[60];
        for (int i = 0; i < 60; i++) {
            b[i] = rnd.nextInt(100);
            s[i] = b[i] > 40 ? 10 * b[i] + rnd.nextInt(200) : 0;
        }
        Correlation.Result r = Correlation.pearson(b, s);
        assertThat(r.r()).isGreaterThan(0.5);
        assertThat(r.p()).isLessThan(0.05);
        assertThat(r.usable()).isTrue();
        assertThat(r.strength()).isEqualTo(Correlation.Strength.STRONG);
    }

    @Test
    void tooFewDaysOrNoLinkIsNotUsed() {
        Random rnd = new Random(2);
        double[] b = new double[60];
        double[] s = new double[60];
        for (int i = 0; i < 60; i++) {
            b[i] = rnd.nextInt(100);
            s[i] = rnd.nextInt(1000);
        }
        assertThat(Correlation.pearson(b, s).usable()).isFalse();

        double[] fewB = {10, 20, 30, 40, 50, 60, 70, 80, 90, 95};
        double[] fewS = {100, 200, 300, 400, 500, 600, 700, 800, 900, 950};
        Correlation.Result few = Correlation.pearson(fewB, fewS);
        assertThat(few.r()).isEqualTo(1.0);
        assertThat(few.usable()).isFalse(); // fewer than 28 days
    }

    @Test
    void constantSeriesHasNoCorrelation() {
        Correlation.Result r = Correlation.pearson(new double[40], new double[40]);
        assertThat(r.usable()).isFalse();
        assertThat(r.strength()).isEqualTo(Correlation.Strength.NONE);
    }
}
