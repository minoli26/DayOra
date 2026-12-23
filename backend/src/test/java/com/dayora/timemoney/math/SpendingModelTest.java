package com.dayora.timemoney.math;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SpendingModelTest {

    private static List<SpendingModel.Week> weeks(int n) {
        List<SpendingModel.Week> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double b = 20 + (i % 4) * 15;
            out.add(new SpendingModel.Week(b, 5000 + 80 * b + (i % 2 == 0 ? 150 : -150)));
        }
        return out;
    }

    @Test
    void fitsTheLineAndPredicts() {
        SpendingModel m = SpendingModel.fit(weeks(12)).orElseThrow();
        assertThat(m.slope()).isCloseTo(80, within(10.0));
        assertThat(m.predict(50)).isCloseTo(9000, within(300.0));
        assertThat(m.r2()).isGreaterThan(0.9);
    }

    @Test
    void needsEnoughWeeks() {
        assertThat(SpendingModel.fit(weeks(4))).isEmpty();
        assertThat(SpendingModel.evaluate(weeks(8))).isEmpty();
    }

    @Test
    void holdOutErrorBeatsPredictingTheAverage() {
        SpendingModel.Evaluation e = SpendingModel.evaluate(weeks(14)).orElseThrow();
        assertThat(e.trainWeeks()).isEqualTo(10);
        assertThat(e.testWeeks()).isEqualTo(4);
        assertThat(e.mae()).isLessThan(e.baselineMae());
        assertThat(e.beatsBaseline()).isTrue();
    }

    @Test
    void heavyWeekNeedsSimilarWeeksThatCostMore() {
        List<HeavyWeek.PastWeek> past = new ArrayList<>();
        LocalDate start = LocalDate.of(2026, 1, 5);
        double[] busy = {30, 32, 70, 28, 31, 75, 29, 33, 72, 30};
        for (int i = 0; i < busy.length; i++) {
            past.add(new HeavyWeek.PastWeek(start.plusWeeks(i), busy[i], busy[i] > 60 ? 9000 : 7000));
        }
        Optional<SpendingModel> model = Optional.empty();
        HeavyWeek.Warning w = HeavyWeek.check(start.plusWeeks(12), 74, past, model, 300).orElseThrow();
        // top quarter starts at 70.5 (75th percentile): weeks 72 and 75 are similar, 70 is not
        assertThat(w.similarWeeks()).isEqualTo(2);
        assertThat(w.extra()).isEqualTo(9000 - (7 * 7000 + 9000) / 8.0);
        assertThat(w.reserve()).isEqualTo(1800);

        assertThat(HeavyWeek.check(start.plusWeeks(12), 33, past, model, 300)).isEmpty();
        List<HeavyWeek.PastWeek> flat = past.stream().map(p -> new HeavyWeek.PastWeek(p.start(), p.busyness(), 7000)).toList();
        assertThat(HeavyWeek.check(start.plusWeeks(12), 74, flat, model, 300)).isEmpty();
        assertThat(HeavyWeek.check(start.plusWeeks(12), 74, past.subList(0, 4), model, 300)).isEmpty();
    }
}
