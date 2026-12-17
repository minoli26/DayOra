package com.dayora.study.assessment.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CountdownTest {

    private final Instant now = Instant.parse("2026-12-14T04:30:00Z");

    @Test
    void urgencyBands() {
        assertThat(Countdown.urgency(now, now.minusSeconds(60))).isEqualTo(Countdown.Urgency.OVERDUE);
        assertThat(Countdown.urgency(now, now.plus(Duration.ofHours(47)))).isEqualTo(Countdown.Urgency.CRITICAL);
        assertThat(Countdown.urgency(now, now.plus(Duration.ofDays(3)))).isEqualTo(Countdown.Urgency.SOON);
        assertThat(Countdown.urgency(now, now.plus(Duration.ofDays(7)))).isEqualTo(Countdown.Urgency.LATER);
    }

    @Test
    void readableText() {
        assertThat(Countdown.text(now, now.plus(Duration.ofDays(3).plusHours(4)))).isEqualTo("3 days 4 hours");
        assertThat(Countdown.text(now, now.plus(Duration.ofDays(1)))).isEqualTo("1 day");
        assertThat(Countdown.text(now, now.plus(Duration.ofHours(5).plusMinutes(20)))).isEqualTo("5 hours 20 min");
        assertThat(Countdown.text(now, now.plus(Duration.ofMinutes(9)))).isEqualTo("9 min");
        assertThat(Countdown.text(now, now.minus(Duration.ofDays(2)))).isEqualTo("overdue by 2 days");
    }

    @Test
    void subtaskPercent() {
        assertThat(Countdown.percent(0, 0)).isZero();
        assertThat(Countdown.percent(1, 3)).isEqualTo(33);
        assertThat(Countdown.percent(2, 3)).isEqualTo(67);
        assertThat(Countdown.percent(4, 4)).isEqualTo(100);
    }
}
