package com.dayora.finance.budget.service;

import com.dayora.finance.budget.domain.Budget;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** E03-02 / E03-03 / E03-04 / E03-05: deterministic money logic. */
class BudgetMathTest {

    @Test
    void weeklyWindowStartsMondayAndMonthlyOnTheFirst() {
        LocalDate saturday = LocalDate.of(2026, 11, 28);
        assertThat(BudgetMath.window(Budget.Period.WEEKLY, saturday))
                .isEqualTo(new BudgetMath.Window(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30)));
        assertThat(BudgetMath.window(Budget.Period.MONTHLY, saturday))
                .isEqualTo(new BudgetMath.Window(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1)));
        var prev = BudgetMath.previous(Budget.Period.MONTHLY, BudgetMath.window(Budget.Period.MONTHLY, saturday));
        assertThat(prev.start()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    @Test
    void progressColoursChangeAt80And100Percent() {
        assertThat(BudgetMath.progress(bd(5000), bd(0), bd(3000)).status()).isEqualTo(BudgetMath.Status.OK);
        assertThat(BudgetMath.progress(bd(5000), bd(0), bd(4000)).status()).isEqualTo(BudgetMath.Status.WARNING);
        var over = BudgetMath.progress(bd(5000), bd(0), bd(6200));
        assertThat(over.status()).isEqualTo(BudgetMath.Status.OVER);
        assertThat(over.remaining()).isEqualByComparingTo("-1200");
        assertThat(over.percentUsed()).isEqualByComparingTo("124.0");
    }

    @Test
    void rolloverCarriesOnlyUnusedPositiveAmount() {
        assertThat(BudgetMath.carried(true, bd(5000), bd(4200))).isEqualByComparingTo("800");
        assertThat(BudgetMath.carried(true, bd(5000), bd(5600))).isEqualByComparingTo("0");
        assertThat(BudgetMath.carried(false, bd(5000), bd(1000))).isEqualByComparingTo("0");
        assertThat(BudgetMath.progress(bd(5000), bd(800), bd(2900)).percentUsed()).isEqualByComparingTo("50.0");
    }

    @Test
    void thresholdsReached() {
        assertThat(BudgetMath.reachedThresholds(new BigDecimal("49.9"))).isEmpty();
        assertThat(BudgetMath.reachedThresholds(new BigDecimal("50.0"))).containsExactly(50);
        assertThat(BudgetMath.reachedThresholds(new BigDecimal("101"))).containsExactly(50, 80, 100);
    }

    @Test
    void suggestionAddsRisingTrendAndRoundsUp() {
        var s = BudgetSuggester.suggest(List.of(bd(8000), bd(8500), bd(9000)));
        // average 8500 + slope 500 = 9000
        assertThat(s.average()).isEqualByComparingTo("8500");
        assertThat(s.trendPerMonth()).isEqualByComparingTo("500");
        assertThat(s.monthly()).isEqualByComparingTo("9000");
        assertThat(s.weekly()).isEqualByComparingTo("2100"); // 9000*12/52 = 2076.9 -> 2100
        assertThat(s.explanation()).contains("Rs. 8,500").contains("rising");
    }

    @Test
    void fallingTrendIsFlooredAt90PercentOfAverage() {
        var s = BudgetSuggester.suggest(List.of(bd(12000), bd(9000), bd(6000)));
        // average 9000, slope -3000 -> 6000, floor 8100
        assertThat(s.monthly()).isEqualByComparingTo("8100");
        assertThat(s.explanation()).contains("falling");
    }

    @Test
    void roundUpToStep() {
        assertThat(BudgetSuggester.roundUp(8401, 100)).isEqualByComparingTo("8500");
        assertThat(BudgetSuggester.roundUp(0, 100)).isEqualByComparingTo("0");
        assertThat(BudgetSuggester.rs(new BigDecimal("12000.4"))).isEqualTo("Rs. 12,000");
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v);
    }
}
