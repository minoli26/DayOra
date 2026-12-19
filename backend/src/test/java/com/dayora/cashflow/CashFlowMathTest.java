package com.dayora.cashflow;

import com.dayora.cashflow.BalanceProjection.Point;
import com.dayora.cashflow.BalanceProjection.Shortage;
import com.dayora.cashflow.SafeToSpendCalculator.Horizon;
import com.dayora.cashflow.SafeToSpendCalculator.Result;
import com.dayora.cashflow.SpendingForecast.Forecast;
import com.dayora.cashflow.SpendingForecast.Source;
import com.dayora.insight.RuleFixtures;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.rule.FactSource.Fact;
import com.dayora.insight.rule.RuleEvaluator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashFlowMathTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);
    private static final Forecast USUAL = new Forecast(rs(500), rs(1000), Source.HISTORY, 56);

    private static BigDecimal rs(double v) {
        return BigDecimal.valueOf(v);
    }

    // ------------------------------------------------------------------ safe-to-spend (E22-01)

    @ParameterizedTest(name = "({0} - {1} - {2} - {3}) / {4} = {5}, short {6}")
    @CsvSource({
            "30000, 12000, 5000, 1000, 12, 1000.00, 0.00",
            "10000,     0,    0,    0,  3, 3333.33, 0.00",  // rounded down, never up
            "10000, 10000,    0,    0,  5,    0.00, 0.00",
            "10000, 12000, 1000,  500,  5,    0.00, 3500.00",
            "-2000,     0,    0,    0,  5,    0.00, 2000.00",
    })
    void safeToSpend(BigDecimal balance, BigDecimal fixed, BigDecimal savings, BigDecimal buffer, int days,
                     BigDecimal perDay, BigDecimal shortfall) {
        Result r = SafeToSpendCalculator.calculate(balance, fixed, savings, buffer, days);
        assertThat(r.perDay()).isEqualByComparingTo(perDay);
        assertThat(r.shortfall()).isEqualByComparingTo(shortfall);
    }

    @Test
    void horizonHandlesMissingAndImmediateIncome() {
        assertThat(SafeToSpendCalculator.horizon(MONDAY, MONDAY.plusDays(4)))
                .isEqualTo(new Horizon(MONDAY.plusDays(4), 4, false));
        assertThat(SafeToSpendCalculator.horizon(MONDAY, MONDAY)).isEqualTo(new Horizon(MONDAY, 1, false));
        assertThat(SafeToSpendCalculator.horizon(MONDAY, null)).isEqualTo(new Horizon(MONDAY.plusDays(30), 30, true));
        assertThatThrownBy(() -> SafeToSpendCalculator.calculate(BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ forecast (E22-04)

    private static Map<LocalDate, BigDecimal> constant(LocalDate from, int days, double weekday, double weekend) {
        Map<LocalDate, BigDecimal> m = new HashMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            m.put(d, rs(SpendingForecast.isWeekend(d) ? weekend : weekday));
        }
        return m;
    }

    @Test
    void weekdaysAndWeekendsAreSmoothedSeparately() {
        LocalDate from = MONDAY.minusDays(56);
        Forecast f = SpendingForecast.forecast(constant(from, 56, 500, 900), from, MONDAY.minusDays(1), 0.3, rs(1), rs(1));
        assertThat(f.source()).isEqualTo(Source.HISTORY);
        assertThat(f.weekday()).isEqualByComparingTo("500");
        assertThat(f.weekend()).isEqualByComparingTo("900");
        assertThat(f.on(MONDAY)).isEqualByComparingTo("500");
        assertThat(f.on(MONDAY.plusDays(5))).isEqualByComparingTo("900");
    }

    @Test
    void aHigherFactorFollowsRecentDaysFaster() {
        LocalDate from = MONDAY.minusDays(28);
        Map<LocalDate, BigDecimal> spent = constant(from, 28, 500, 500);
        spent.put(MONDAY.minusDays(3), rs(1500));
        // the last weekday was three times as high: 0.3 x 1500 + 0.7 x 500
        assertThat(SpendingForecast.forecast(spent, from, MONDAY.minusDays(1), 0.3, rs(1), rs(1)).weekday())
                .isEqualByComparingTo("800");
        assertThat(SpendingForecast.forecast(spent, from, MONDAY.minusDays(1), 0.8, rs(1), rs(1)).weekday())
                .isEqualByComparingTo("1300");
    }

    @Test
    void lessThanFourWeeksUsesTheDefaults() {
        LocalDate from = MONDAY.minusDays(27);
        Forecast f = SpendingForecast.forecast(constant(from, 27, 500, 900), from, MONDAY.minusDays(1), 0.3, rs(600), rs(800));
        assertThat(f).isEqualTo(new Forecast(new BigDecimal("600.00"), new BigDecimal("800.00"), Source.DEFAULT, 27));
        assertThat(SpendingForecast.forecast(Map.of(), null, MONDAY, 0.3, rs(600), rs(800)).historyDays()).isZero();
    }

    // ------------------------------------------------------------------ projection (E22-05, E22-06)

    @Test
    void projectsBillsAndEverydaySpendingUntilTheIncome() {
        Map<LocalDate, BigDecimal> bills = Map.of(MONDAY.plusDays(2), rs(3000));
        List<Point> p = BalanceProjection.project(rs(6000), MONDAY, MONDAY.plusDays(4), bills, USUAL, rs(200));
        // today only the remaining Rs. 300 of a usual day is added
        assertThat(p).extracting(x -> x.balance().intValue()).containsExactly(5700, 5200, 1700, 1200);
        assertThat(p.getLast().date()).isEqualTo(MONDAY.plusDays(3));
        assertThat(BalanceProjection.shortage(p, rs(6000), MONDAY, bills)).isNull();
        // income expected today: the rest of today still counts
        assertThat(BalanceProjection.project(rs(100), MONDAY, MONDAY, Map.of(), USUAL, rs(900)))
                .containsExactly(new Point(MONDAY, new BigDecimal("100.00")));
    }

    @Test
    void shortageNamesTheDayAndTheLimitThatPreventsIt() {
        Map<LocalDate, BigDecimal> bills = Map.of(MONDAY.plusDays(3), rs(3000));
        List<Point> p = BalanceProjection.project(rs(4000), MONDAY, MONDAY.plusDays(5), bills, USUAL, rs(0));
        Shortage s = BalanceProjection.shortage(p, rs(4000), MONDAY, bills);
        assertThat(s.date()).isEqualTo(MONDAY.plusDays(3));
        assertThat(s.shortBy()).isEqualByComparingTo("1000");
        // Rs. 1,000 is left after the bill for five days
        assertThat(s.dailyLimit()).isEqualByComparingTo("200");
        List<Point> limited = BalanceProjection.project(rs(4000), MONDAY, MONDAY.plusDays(5), bills,
                new Forecast(s.dailyLimit(), s.dailyLimit(), Source.HISTORY, 56), rs(0));
        assertThat(limited).allMatch(x -> x.balance().signum() >= 0);

        Map<LocalDate, BigDecimal> tooMuch = Map.of(MONDAY.plusDays(1), rs(9000));
        assertThat(BalanceProjection.shortage(BalanceProjection.project(rs(4000), MONDAY, MONDAY.plusDays(5), tooMuch,
                USUAL, rs(0)), rs(4000), MONDAY, tooMuch).dailyLimit()).isEqualByComparingTo("0");
    }

    @Test
    void shortageRules() {
        var rules = RuleFixtures.load("V25__cash_flow.sql");
        Map<String, Object> v = new HashMap<>(Map.of("shortBy", rs(1000), "shortDate", MONDAY.plusDays(5),
                "daysUntil", 5L, "dailyLimit", new BigDecimal("200.00"), "untilDate", MONDAY.plusDays(9),
                "balance", rs(4000), "bills", rs(3000), "usualDaily", rs(642)));
        var m = RuleEvaluator.evaluate(rules.get("CASH_SHORTAGE"), new Fact("k", v)).orElseThrow();
        assertThat(m.title()).isEqualTo("You will be Rs. 1,000 short on Sat 26 Dec");
        assertThat(m.message()).startsWith("Keep everyday spending to Rs. 200 a day until Wed 30 Dec");
        assertThat(m.severity()).isEqualTo(Severity.WARNING);
        assertThat(RuleEvaluator.evaluate(rules.get("CASH_SHORTAGE_BILLS"), new Fact("k", v))).isEmpty();

        v.put("dailyLimit", new BigDecimal("0.00"));
        assertThat(RuleEvaluator.evaluate(rules.get("CASH_SHORTAGE"), new Fact("k", v))).isEmpty();
        assertThat(RuleEvaluator.evaluate(rules.get("CASH_SHORTAGE_BILLS"), new Fact("k", v)).orElseThrow().severity())
                .isEqualTo(Severity.CRITICAL);
    }
}
