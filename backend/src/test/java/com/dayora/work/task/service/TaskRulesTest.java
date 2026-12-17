package com.dayora.work.task.service;

import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.service.TaskRules.Quadrant;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TaskRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-14T09:00:00Z");

    @Test
    void unsetUrgentFlagFollowsTheTwoDayWindow() {
        assertThat(TaskRules.urgent(null, NOW.plus(Duration.ofHours(47)), NOW)).isTrue();
        assertThat(TaskRules.urgent(null, NOW.plus(Duration.ofDays(2)), NOW)).isTrue();
        assertThat(TaskRules.urgent(null, NOW.plus(Duration.ofHours(49)), NOW)).isFalse();
        assertThat(TaskRules.urgent(null, null, NOW)).isFalse();
        assertThat(TaskRules.urgent(false, NOW.minusSeconds(60), NOW)).isFalse();
        assertThat(TaskRules.urgent(true, null, NOW)).isTrue();
    }

    @Test
    void quadrantsRoundTrip() {
        for (Quadrant q : Quadrant.values()) {
            assertThat(TaskRules.quadrant(TaskRules.importantOf(q), TaskRules.urgentOf(q))).isEqualTo(q);
        }
        assertThat(TaskRules.quadrant(true, true)).isEqualTo(Quadrant.DO);
        assertThat(TaskRules.quadrant(false, false)).isEqualTo(Quadrant.ELIMINATE);
    }

    @Test
    void overdueIgnoresDoneTasks() {
        assertThat(TaskRules.overdue(WorkTask.Status.TODO, NOW.minusSeconds(1), NOW)).isTrue();
        assertThat(TaskRules.overdue(WorkTask.Status.DONE, NOW.minusSeconds(1), NOW)).isFalse();
        assertThat(TaskRules.overdue(WorkTask.Status.REVIEW, null, NOW)).isFalse();
    }

    @Test
    void tagsAreCleaned() {
        assertThat(TaskRules.tags(Arrays.asList(" Client ", "#frontend", "client", "", null, "x".repeat(40))))
                .containsExactly("client", "frontend", "x".repeat(30));
        assertThat(TaskRules.tags(null)).isEmpty();
        assertThat(TaskRules.progress(3, 4)).isEqualTo(75);
        assertThat(TaskRules.progress(0, 0)).isZero();
        assertThat(TaskRules.tags(List.of("# "))).isEmpty();
    }
}
