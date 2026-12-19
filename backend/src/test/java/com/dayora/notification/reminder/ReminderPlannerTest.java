package com.dayora.notification.reminder;

import com.dayora.notification.reminder.ReminderPlanner.Armed;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderPlannerTest {

    private static final Instant NOW = Instant.parse("2026-12-19T04:00:00Z");
    private static final Instant IN_2H = NOW.plus(Duration.ofHours(2));
    private static final Instant TOMORROW = NOW.plus(Duration.ofHours(26));

    @Test
    void armsTheFirstOccurrenceWhoseReminderIsStillAhead() {
        assertThat(ReminderPlanner.next(List.of(IN_2H, TOMORROW), 60, NOW, null, false))
                .contains(new Armed(IN_2H, NOW.plus(Duration.ofHours(1))));
        // one day before the event in two hours has passed, so it waits for tomorrow's occurrence
        assertThat(ReminderPlanner.next(List.of(IN_2H, TOMORROW), 1440, NOW, null, false))
                .contains(new Armed(TOMORROW, IN_2H));
        assertThat(ReminderPlanner.next(List.of(IN_2H), 1440, NOW, null, false)).isEmpty();
    }

    @Test
    void neverAnnouncesTheSameOccurrenceTwiceOrThePast() {
        assertThat(ReminderPlanner.next(List.of(NOW.minusSeconds(60), IN_2H), 60, NOW, IN_2H, true)).isEmpty();
    }

    @Test
    void anItemMovedCloserIsAnnouncedRightAway() {
        assertThat(ReminderPlanner.next(List.of(IN_2H), 1440, NOW, null, true)).contains(new Armed(IN_2H, NOW));
    }

    @Test
    void describesTheLeadTime() {
        assertThat(ReminderPlanner.lead(NOW, NOW)).isEqualTo("now");
        assertThat(ReminderPlanner.lead(NOW, NOW.plusSeconds(60))).isEqualTo("in 1 minute");
        assertThat(ReminderPlanner.lead(NOW, IN_2H.minusSeconds(8))).isEqualTo("in 2 hours");
        assertThat(ReminderPlanner.lead(NOW, NOW.plus(Duration.ofDays(1)).minusSeconds(10))).isEqualTo("in 1 day");
    }
}
