package com.dayora.notification.prefs;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class QuietHoursTest {

    @Test
    void coversAWindowAcrossMidnight() {
        QuietHours q = new QuietHours(true, LocalTime.of(23, 0), LocalTime.of(6, 0));
        assertThat(q.covers(LocalTime.of(23, 0))).isTrue();
        assertThat(q.covers(LocalTime.of(2, 0))).isTrue();
        assertThat(q.covers(LocalTime.of(6, 0))).isFalse();
        assertThat(q.covers(LocalTime.of(22, 59))).isFalse();
    }

    @Test
    void coversADaytimeWindowAndCanBeOff() {
        assertThat(new QuietHours(true, LocalTime.of(13, 0), LocalTime.of(15, 0)).covers(LocalTime.of(14, 0))).isTrue();
        assertThat(new QuietHours(true, LocalTime.of(13, 0), LocalTime.of(15, 0)).covers(LocalTime.of(15, 0))).isFalse();
        assertThat(new QuietHours(false, LocalTime.of(0, 0), LocalTime.of(23, 59)).covers(LocalTime.NOON)).isFalse();
        assertThat(new QuietHours(true, LocalTime.NOON, LocalTime.NOON).covers(LocalTime.NOON)).isFalse();
    }
}
