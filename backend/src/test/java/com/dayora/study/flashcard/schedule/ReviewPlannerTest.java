package com.dayora.study.flashcard.schedule;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** E13-04 review length and start time. */
class ReviewPlannerTest {

    @Test
    void lengthGrowsWithDueCardsBetween10And45Minutes() {
        assertThat(ReviewPlanner.minutesFor(1)).isEqualTo(10);
        assertThat(ReviewPlanner.minutesFor(20)).isEqualTo(15);
        assertThat(ReviewPlanner.minutesFor(40)).isEqualTo(30);
        assertThat(ReviewPlanner.minutesFor(500)).isEqualTo(45);
    }

    @Test
    void startsAtTheNextQuarterHour() {
        assertThat(ReviewPlanner.roundUp(Instant.parse("2026-12-23T10:07:00Z"))).isEqualTo(Instant.parse("2026-12-23T10:15:00Z"));
        assertThat(ReviewPlanner.roundUp(Instant.parse("2026-12-23T10:30:00Z"))).isEqualTo(Instant.parse("2026-12-23T10:30:00Z"));
    }
}
