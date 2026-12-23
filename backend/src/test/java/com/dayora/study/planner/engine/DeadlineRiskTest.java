package com.dayora.study.planner.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.dayora.study.planner.engine.PlannerFixtures.NOW;
import static com.dayora.study.planner.engine.PlannerFixtures.assignment;
import static com.dayora.study.planner.engine.PlannerFixtures.week;
import static org.assertj.core.api.Assertions.assertThat;

class DeadlineRiskTest {

    @Test
    void enoughTimeIsLowRisk() {
        DeadlineRisk.Result r = DeadlineRisk.of(assignment("Lab", 5, 10, 3, 2), week(7), 180, 60, NOW);
        assertThat(r.level()).isEqualTo(DeadlineRisk.Level.LOW);
        assertThat(r.unplannedMinutes()).isEqualTo(180);
        assertThat(r.extraBlocks()).isEqualTo(3);
    }

    @Test
    void moreWorkThanUsableTimeIsHighRisk() {
        // 1 day left: free time today is 2 + 2 + 6 = 10 h, half usable = 5 h, but at most 3 h a day
        DeadlineRisk.Result r = DeadlineRisk.of(assignment("Project", 1, 40, 8, 4), week(7), 180, 60, NOW);
        assertThat(r.usableMinutes()).isEqualTo(180);
        assertThat(r.risk()).isGreaterThan(1);
        assertThat(r.level()).isEqualTo(DeadlineRisk.Level.HIGH);
    }

    @Test
    void plannedWorkLowersTheRisk() {
        StudyItem item = assignment("Project", 1, 40, 8, 4);
        DeadlineRisk.Result planned = DeadlineRisk.of(item.withCovered(8 * 60), week(7), 180, 60, NOW);
        assertThat(planned.risk()).isZero();
        assertThat(planned.extraBlocks()).isZero();
    }

    @Test
    void noFreeTimeIsTheHighestRisk() {
        DeadlineRisk.Result r = DeadlineRisk.of(assignment("Essay", 2, 20, 2, 2), List.of(), 180, 60, NOW);
        assertThat(r.risk()).isEqualTo(9.99);
    }
}
