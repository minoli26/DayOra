package com.dayora.balance.math;

import com.dayora.balance.math.BalanceScore.DimensionScore;
import com.dayora.balance.math.BalanceScore.Suggestion;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceScoreTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 14);

    private static WeekInputs week(List<WeekInputs.BudgetUse> budgets, List<WeekInputs.GoalPace> goals, int due,
                                   int onTime, int planned, int studied, Double quiz, int lateNights, int rest,
                                   int habitDone, int habitTarget) {
        return new WeekInputs(MON, 7, budgets, goals, due, onTime, due > onTime ? List.of("Lab report") : List.of(),
                planned, studied, quiz, quiz == null ? 0 : 2, lateNights,
                lateNights > 0 ? List.of(MON.plusDays(2)) : List.of(), rest, habitDone, habitTarget);
    }

    private static Map<Dimension, Integer> equal() {
        Map<Dimension, Integer> w = new EnumMap<>(Dimension.class);
        for (Dimension d : Dimension.values()) {
            w.put(d, 25);
        }
        return w;
    }

    @Test
    void eachDimensionCombinesItsPartsWithTheirWeights() {
        // Food 20% over its limit (adherence 0.8), Transport within (1.0): 0.9; goal at half its pace: 0.5
        WeekInputs in = week(List.of(new WeekInputs.BudgetUse("Food", 5000, 6000),
                        new WeekInputs.BudgetUse("Transport", 2000, 1500)),
                List.of(new WeekInputs.GoalPace("Laptop", 5000, 10000)),
                4, 3, 600, 300, 80.0, 2, 5, 3, 6);
        Map<Dimension, DimensionScore> d = BalanceScore.dimensions(in);
        assertThat(d.get(Dimension.FINANCIAL).score()).isEqualTo(74);     // 100 x (0.6 x 0.9 + 0.4 x 0.5)
        assertThat(d.get(Dimension.PRODUCTIVITY).score()).isEqualTo(75);  // 3 of 4 on time
        assertThat(d.get(Dimension.LEARNING).score()).isEqualTo(62);      // 0.6 x 0.5 + 0.4 x 0.8
        // sleep 1 - 2/7, rest 5/7, habits 3/6: 0.4 x 0.714 + 0.3 x 0.714 + 0.3 x 0.5 = 0.65
        assertThat(d.get(Dimension.WELLBEING).score()).isEqualTo(65);
        assertThat(BalanceScore.weighted(scores(d), equal())).isEqualTo(69);
    }

    @Test
    void missingDataIsLeftOutInsteadOfCountingAsZero() {
        WeekInputs in = week(List.of(), List.of(), 0, 0, 0, 0, null, 0, 7, 0, 0);
        Map<Dimension, DimensionScore> d = BalanceScore.dimensions(in);
        assertThat(d.get(Dimension.FINANCIAL).score()).isNull();
        assertThat(d.get(Dimension.PRODUCTIVITY).score()).isNull();
        assertThat(d.get(Dimension.LEARNING).score()).isNull();
        assertThat(d.get(Dimension.WELLBEING).score()).isEqualTo(100);  // sleep and rest only, renormalised
        assertThat(BalanceScore.weighted(scores(d), equal())).isEqualTo(100);
        assertThat(BalanceScore.weighted(new EnumMap<>(Dimension.class), equal())).isNull();
    }

    @Test
    void customWeightsChangeTheOverallScore() {
        Map<Dimension, Integer> s = new EnumMap<>(Dimension.class);
        s.put(Dimension.FINANCIAL, 40);
        s.put(Dimension.PRODUCTIVITY, 80);
        s.put(Dimension.LEARNING, 60);
        s.put(Dimension.WELLBEING, 100);
        assertThat(BalanceScore.weighted(s, equal())).isEqualTo(70);
        Map<Dimension, Integer> money = new EnumMap<>(Map.of(Dimension.FINANCIAL, 70, Dimension.PRODUCTIVITY, 10,
                Dimension.LEARNING, 10, Dimension.WELLBEING, 10));
        assertThat(BalanceScore.weighted(s, money)).isEqualTo(52);
        // a dimension weighted 0 is ignored, also when it has no data
        Map<Dimension, Integer> noMoney = new EnumMap<>(Map.of(Dimension.FINANCIAL, 0, Dimension.PRODUCTIVITY, 50,
                Dimension.LEARNING, 25, Dimension.WELLBEING, 25));
        assertThat(BalanceScore.weighted(s, noMoney)).isEqualTo(80);
    }

    @Test
    void theWeakestAreaGetsAConcreteSuggestionWithItsReason() {
        WeekInputs in = week(List.of(new WeekInputs.BudgetUse("Food", 5000, 9000)), List.of(),
                2, 2, 0, 0, null, 0, 7, 0, 0);
        Map<Dimension, DimensionScore> d = BalanceScore.dimensions(in);
        Suggestion s = BalanceScore.weakest(d, in, equal());
        assertThat(s.dimension()).isEqualTo(Dimension.FINANCIAL);
        assertThat(s.title()).isEqualTo("Bring Food back within budget");
        assertThat(s.reason()).contains("Rs. 9,000").contains("Rs. 5,000");
        assertThat(s.link()).isEqualTo("/budgets");

        WeekInputs tired = week(List.of(), List.of(), 2, 2, 0, 0, null, 3, 2, 0, 0);
        Suggestion t = BalanceScore.weakest(BalanceScore.dimensions(tired), tired, equal());
        assertThat(t.dimension()).isEqualTo(Dimension.WELLBEING);
        assertThat(t.reason()).contains("3 nights").contains("Wed");
    }

    @Test
    void aDimensionWeightedZeroIsNeverSuggested() {
        WeekInputs in = week(List.of(new WeekInputs.BudgetUse("Food", 5000, 9000)), List.of(),
                2, 1, 0, 0, null, 0, 7, 0, 0);
        Map<Dimension, Integer> w = new EnumMap<>(Map.of(Dimension.FINANCIAL, 0, Dimension.PRODUCTIVITY, 50,
                Dimension.LEARNING, 25, Dimension.WELLBEING, 25));
        assertThat(BalanceScore.weakest(BalanceScore.dimensions(in), in, w).dimension())
                .isEqualTo(Dimension.PRODUCTIVITY);
    }

    private static Map<Dimension, Integer> scores(Map<Dimension, DimensionScore> d) {
        Map<Dimension, Integer> m = new EnumMap<>(Dimension.class);
        d.forEach((k, v) -> m.put(k, v.score()));
        return m;
    }
}
