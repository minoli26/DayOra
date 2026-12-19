package com.dayora.today;

import com.dayora.today.service.PriorityMath;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PriorityMathTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private static final Instant NOON = Instant.parse("2026-12-21T06:30:00Z"); // 12:00 in Colombo

    @Test
    void urgencyFallsWithTheDistanceToTheDeadline() {
        assertThat(PriorityMath.urgency(NOON.minusSeconds(60), NOON)).isEqualTo(1);
        assertThat(PriorityMath.urgency(NOON, NOON)).isCloseTo(0.95, within(1e-9));
        assertThat(PriorityMath.urgency(NOON.plus(Duration.ofDays(7)), NOON)).isCloseTo(0.525, within(1e-9));
        assertThat(PriorityMath.urgency(NOON.plus(Duration.ofDays(60)), NOON)).isEqualTo(0.1);
        assertThat(PriorityMath.urgency(null, NOON)).isEqualTo(0.05);
    }

    @Test
    void scoreCombinesUrgencyAndImportance() {
        assertThat(PriorityMath.score(1, 1)).isEqualTo(100);
        assertThat(PriorityMath.score(1, 0.5)).isEqualTo(80);
        // an overdue medium task beats an urgent one that is due in two weeks
        assertThat(PriorityMath.score(1, 0.5)).isGreaterThan(PriorityMath.score(0.1, 1));
    }

    @Test
    void aToDoForTodayIsNotOverdueAtNoon() {
        Instant today = Instant.parse("2026-12-20T18:30:00Z"); // midnight in Colombo
        assertThat(PriorityMath.dueText(today, false, NOON, ZONE)).isEqualTo("Due today");
        assertThat(PriorityMath.dueText(today, true, NOON, ZONE)).isEqualTo("Overdue since earlier today");
        assertThat(PriorityMath.dueText(today.minus(Duration.ofDays(1)), false, NOON, ZONE))
                .isEqualTo("Overdue since Sun 20 Dec");
        assertThat(PriorityMath.dueText(NOON.plus(Duration.ofDays(1)), true, NOON, ZONE)).isEqualTo("Due tomorrow");
        assertThat(PriorityMath.dueText(NOON.plus(Duration.ofDays(5)), true, NOON, ZONE)).isEqualTo("Due in 5 days");
        assertThat(PriorityMath.dueText(null, true, NOON, ZONE)).isEqualTo("No deadline");
    }
}
