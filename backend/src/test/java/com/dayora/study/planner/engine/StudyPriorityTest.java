package com.dayora.study.planner.engine;

import org.junit.jupiter.api.Test;

import static com.dayora.study.planner.engine.PlannerFixtures.NOW;
import static com.dayora.study.planner.engine.PlannerFixtures.assignment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StudyPriorityTest {

    @Test
    void followsTheDocumentedFormula() {
        // 7 days left: U = 1 - 7/21 = 0.667; W = 25/50 = 0.5; E = 10/20 = 0.5; D = (3-1)/4 = 0.5
        StudyItem item = assignment("Report", 7, 25, 10, 3);
        StudyPriority.Breakdown b = StudyPriority.of(item, NOW);
        assertThat(b.urgency()).isCloseTo(0.67, within(0.01));
        assertThat(b.weight()).isEqualTo(0.5);
        assertThat(b.effort()).isEqualTo(0.5);
        assertThat(b.difficulty()).isEqualTo(0.5);
        double expected = 100 * (0.40 * (1 - 7 / 21.0) + 0.25 * 0.5 + 0.20 * 0.5 + 0.15 * 0.5);
        assertThat(b.score()).isCloseTo(expected, within(0.1));
    }

    @Test
    void everyPartIsClampedBetweenZeroAndOne() {
        StudyPriority.Breakdown far = StudyPriority.of(assignment("Far", 60, 0, 0, 1), NOW);
        assertThat(far.score()).isZero();
        StudyPriority.Breakdown max = StudyPriority.of(assignment("Max", 0.01, 100, 50, 5), NOW);
        assertThat(max.score()).isCloseTo(100, within(0.1));
    }

    @Test
    void scoreChangesWhenTheInputsChange() {
        StudyItem item = assignment("Lab", 10, 20, 6, 2);
        double before = StudyPriority.score(item, NOW);
        StudyItem halfDone = new StudyItem(item.kind(), item.id(), item.moduleId(), item.moduleCode(), item.title(),
                item.deadline(), item.weight(), item.effortHours(), 50, item.difficulty(), 0);
        assertThat(StudyPriority.score(halfDone, NOW)).isLessThan(before);
        assertThat(StudyPriority.score(item, NOW.plusSeconds(5 * 86_400))).isGreaterThan(before);
    }

    @Test
    void nearDeadlineBeatsHeavyWeightFarAway() {
        double near = StudyPriority.score(assignment("Quiz prep", 1, 5, 2, 2), NOW);
        double far = StudyPriority.score(assignment("Final project", 20, 40, 8, 3), NOW);
        assertThat(near).isGreaterThan(far);
    }
}
