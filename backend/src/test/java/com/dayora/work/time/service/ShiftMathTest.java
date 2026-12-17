package com.dayora.work.time.service;

import com.dayora.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShiftMathTest {

    @Test
    void masksRoundTrip() {
        short weekend = ShiftMath.mask(List.of(6, 7));
        assertThat(weekend).isEqualTo((short) 0b1100000);
        assertThat(ShiftMath.days(weekend)).containsExactly(6, 7);
        assertThat(ShiftMath.days(ShiftMath.mask(List.of(3, 1, 1)))).containsExactly(1, 3);
        assertThatThrownBy(() -> ShiftMath.mask(List.of())).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ShiftMath.mask(List.of(8))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void occurrencesRespectTheDateRange() {
        short weekend = ShiftMath.mask(List.of(6, 7));
        // 2026-12-14 is a Monday.
        LocalDate mon = LocalDate.of(2026, 12, 14);
        assertThat(ShiftMath.occurrences(weekend, mon.minusMonths(1), null, mon, mon.plusDays(13)))
                .containsExactly(mon.plusDays(5), mon.plusDays(6), mon.plusDays(12), mon.plusDays(13));
        assertThat(ShiftMath.occurrences(weekend, mon.plusDays(6), mon.plusDays(12), mon, mon.plusDays(13)))
                .containsExactly(mon.plusDays(6), mon.plusDays(12));
        assertThat(ShiftMath.minutesPerWeek(weekend, LocalTime.of(8, 0), LocalTime.of(14, 0))).isEqualTo(720);
    }

    @Test
    void overlapVarianceAndPercent() {
        Instant t = Instant.parse("2026-12-14T08:00:00Z");
        assertThat(ShiftMath.overlapMinutes(t, t.plusSeconds(3600), t.plusSeconds(1800), t.plusSeconds(7200))).isEqualTo(30);
        assertThat(ShiftMath.overlapMinutes(t, t.plusSeconds(60), t.plusSeconds(60), t.plusSeconds(120))).isZero();
        assertThat(ShiftMath.variancePercent(120, 150)).isEqualTo(25);
        assertThat(ShiftMath.variancePercent(120, 90)).isEqualTo(-25);
        assertThat(ShiftMath.variancePercent(null, 90)).isNull();
        assertThat(ShiftMath.percentOfLimit(2700, 40)).isEqualTo(113);
    }
}
