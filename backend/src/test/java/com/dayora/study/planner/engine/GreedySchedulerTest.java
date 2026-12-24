package com.dayora.study.planner.engine;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.dayora.study.planner.engine.PlannerFixtures.NOW;
import static com.dayora.study.planner.engine.PlannerFixtures.ZONE;
import static com.dayora.study.planner.engine.PlannerFixtures.assignment;
import static com.dayora.study.planner.engine.PlannerFixtures.at;
import static com.dayora.study.planner.engine.PlannerFixtures.week;
import static org.assertj.core.api.Assertions.assertThat;

class GreedySchedulerTest {

    private static final Preferences PREFS = new Preferences(Set.of(Preferences.Window.EVENING), 180, 60, 15, true);

    @Test
    void placesAllWorkInsideFreeTimeBeforeTheDeadline() {
        StudyItem report = assignment("Report", 4, 30, 5, 3);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(report), week(7), Map.of(), PREFS, ZONE, NOW);

        assertThat(plan.unscheduled()).isEmpty();
        assertThat(plan.blocks()).hasSize(5);
        assertThat(plan.blocks()).allSatisfy(b -> {
            assertThat(b.end()).isBeforeOrEqualTo(report.deadline());
            assertThat(week(7)).anySatisfy(s -> {
                assertThat(b.start()).isAfterOrEqualTo(s.start());
                assertThat(b.end()).isBeforeOrEqualTo(s.end());
            });
            assertThat(b.start().atZone(ZONE).getMinute() % 15).isZero();
        });
    }

    @Test
    void blocksNeverOverlapAndKeepABreak() {
        List<StudyItem> items = List.of(assignment("A", 3, 30, 6, 3), assignment("B", 5, 20, 6, 2));
        List<GreedyScheduler.Placed> blocks = GreedyScheduler.plan(items, week(7), Map.of(), PREFS, ZONE, NOW).blocks();
        for (int i = 1; i < blocks.size(); i++) {
            Duration gap = Duration.between(blocks.get(i - 1).end(), blocks.get(i).start());
            assertThat(gap).isGreaterThanOrEqualTo(Duration.ofMinutes(15));
        }
    }

    @Test
    void respectsTheDailyMaximumIncludingExistingStudy() {
        StudyItem big = assignment("Thesis chapter", 3, 40, 20, 4);
        Map<LocalDate, Integer> existing = Map.of(LocalDate.of(2026, 3, 2), 120);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(big), week(7), existing, PREFS, ZONE, NOW);

        Map<LocalDate, Integer> perDay = new HashMap<>(existing);
        plan.blocks().forEach(b -> perDay.merge(b.start().atZone(ZONE).toLocalDate(), b.minutes(), Integer::sum));
        assertThat(perDay.values()).allSatisfy(m -> assertThat(m).isLessThanOrEqualTo(180));
        // 3 days x 180 minutes - 120 already used = 420 minutes; the rest does not fit and is reported
        assertThat(plan.unscheduled()).singleElement().satisfies(s -> assertThat(s.minutes()).isEqualTo(20 * 60 - 420));
    }

    @Test
    void highestPriorityGetsTheEarliestTime() {
        StudyItem urgent = assignment("Due tomorrow", 1.5, 20, 2, 3);
        StudyItem later = assignment("Due next week", 6, 20, 2, 3);
        List<GreedyScheduler.Placed> blocks = GreedyScheduler.plan(List.of(later, urgent), week(7), Map.of(), PREFS,
                ZONE, NOW).blocks();
        GreedyScheduler.Placed first = blocks.getFirst();
        assertThat(first.item()).isEqualTo(urgent);
        assertThat(first.priority()).isGreaterThan(blocks.getLast().priority());
    }

    @Test
    void aTightDeadlineIsNotStarvedByAMoreImportantItemDueLater() {
        // the exam scores higher, but the lab is due in two days and needs most of the free time before then
        StudyItem exam = assignment("Final exam revision", 5, 60, 16, 5);
        StudyItem lab = assignment("Lab report", 2, 5, 5, 1);
        assertThat(StudyPriority.score(exam, NOW)).isGreaterThan(StudyPriority.score(lab, NOW));
        Preferences prefs = new Preferences(Set.of(Preferences.Window.EVENING), 240, 60, 15, true);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(exam, lab), week(7), Map.of(), prefs, ZONE, NOW);

        int labMinutes = plan.blocks().stream().filter(b -> b.item().equals(lab)).mapToInt(GreedyScheduler.Placed::minutes).sum();
        assertThat(labMinutes).isEqualTo(5 * 60);
        assertThat(plan.unscheduled()).noneMatch(s -> s.item().equals(lab));
        assertThat(plan.blocks()).anySatisfy(b -> assertThat(b.reason()).contains("little time left"));
    }

    @Test
    void prefersTheChosenWindowAndAvoidsLateNight() {
        StudyItem item = assignment("Essay", 6, 20, 3, 2);
        Preferences morning = new Preferences(Set.of(Preferences.Window.MORNING), 180, 60, 15, true);
        List<GreedyScheduler.Placed> blocks = GreedyScheduler.plan(List.of(item), week(7), Map.of(), morning, ZONE, NOW)
                .blocks();
        assertThat(blocks).allSatisfy(b -> {
            LocalTime t = b.start().atZone(ZONE).toLocalTime();
            assertThat(t).isBefore(LocalTime.NOON);
            assertThat(b.reason()).contains("your preferred time");
        });
        // spread over days rather than three blocks on one morning
        assertThat(blocks.stream().map(b -> b.start().atZone(ZONE).toLocalDate()).distinct()).hasSizeGreaterThan(1);
    }

    @Test
    void skipsWeekendsWhenAskedTo() {
        StudyItem item = assignment("Long project", 14, 30, 12, 3);
        Preferences noWeekend = new Preferences(Set.of(Preferences.Window.EVENING), 120, 60, 15, false);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(item), week(14), Map.of(), noWeekend, ZONE, NOW);
        assertThat(plan.blocks()).isNotEmpty().allSatisfy(b -> assertThat(b.start().atZone(ZONE).getDayOfWeek())
                .isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
    }

    @Test
    void usesShortGapsBeforeSayingThatWorkDoesNotFit() {
        StudyItem item = assignment("Essay", 3, 30, 1.5, 3);
        List<GreedyScheduler.Slot> gaps = List.of(new GreedyScheduler.Slot(at(0, 18, 0), at(0, 18, 45)),
                new GreedyScheduler.Slot(at(1, 18, 0), at(1, 18, 45)), new GreedyScheduler.Slot(at(2, 9, 0), at(2, 9, 20)));
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(item), gaps, Map.of(), PREFS, ZONE, NOW);
        assertThat(plan.blocks()).extracting(GreedyScheduler.Placed::minutes).containsExactly(45, 45);
        assertThat(plan.unscheduled()).isEmpty();
    }

    @Test
    void ignoresFreeTimeThatHasPassed() {
        StudyItem item = assignment("Today", 0.5, 10, 1, 1);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(List.of(item), week(1), Map.of(), PREFS, ZONE,
                at(0, 17, 5));
        assertThat(plan.blocks()).singleElement().satisfies(b -> assertThat(b.start()).isAfterOrEqualTo(at(0, 17, 15)));
    }

    @Test
    void plansABusyWeekInUnderTwoSeconds() {
        List<StudyItem> items = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            items.add(assignment("Item " + i, 2 + i % 7, 10 + i, 2 + i % 5, 1 + i % 5));
        }
        long started = System.nanoTime();
        GreedyScheduler.Plan plan = GreedyScheduler.plan(items, week(7),
                Map.of(), new Preferences(Set.of(Preferences.Window.EVENING), 600, 30, 10, true), ZONE, NOW);
        long ms = (System.nanoTime() - started) / 1_000_000;
        assertThat(plan.blocks()).isNotEmpty();
        assertThat(ms).isLessThan(2000);
    }
}
