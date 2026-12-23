package com.dayora.evaluation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationTest {

    private static final LocalDate FIRST = LocalDate.of(2026, 9, 1);

    @Test
    void aStableWeeklyPatternIsForecastBetterThanTheBaselines() {
        // weekdays Rs. 600, weekends Rs. 1,500, with a small wobble
        Map<LocalDate, BigDecimal> spent = new TreeMap<>();
        LocalDate last = FIRST.plusDays(89);
        for (LocalDate d = FIRST; !d.isAfter(last); d = d.plusDays(1)) {
            double base = Evaluation.weekend(d) ? 1500 : 600;
            spent.put(d, BigDecimal.valueOf(base + (d.getDayOfMonth() % 3 - 1) * 40));
        }
        var b = Evaluation.backtest(spent, FIRST, last, 28, 0.3);
        assertThat(b.testDays()).isEqualTo(28);
        assertThat(b.forecastMae()).isLessThan(b.meanBaselineMae());
        assertThat(b.forecastMae()).isLessThan(60);
    }

    @Test
    void theBacktestNeverUsesTheDayItPredicts() {
        Map<LocalDate, BigDecimal> spent = new TreeMap<>();
        LocalDate last = FIRST.plusDays(59);
        for (LocalDate d = FIRST; !d.isAfter(last); d = d.plusDays(1)) {
            spent.put(d, BigDecimal.valueOf(500));
        }
        spent.put(last, BigDecimal.valueOf(50000));   // a shock on the last day cannot be foreseen
        var b = Evaluation.backtest(spent, FIRST, last, 1, 0.3);
        assertThat(b.forecastMae()).isGreaterThan(49000);
    }

    @Test
    void injectedAnomaliesAreFoundAndOrdinaryExpensesAreNot() {
        List<Double> lunches = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            lunches.add(400.0 + (i % 5) * 20);
        }
        var d = Evaluation.detection(List.of(lunches, List.of(100.0, 120.0)), 5);
        assertThat(d.injected()).isEqualTo(1);       // the small category is skipped
        assertThat(d.caught()).isEqualTo(1);
        assertThat(d.realFlagged()).isZero();
        assertThat(d.recall()).isEqualTo(1.0);
        assertThat(d.precision()).isEqualTo(1.0);
        assertThat(Evaluation.flagged(5000, lunches)).isTrue();
        assertThat(Evaluation.flagged(480, lunches)).isFalse();
    }
}
