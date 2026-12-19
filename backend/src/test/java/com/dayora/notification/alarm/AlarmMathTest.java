package com.dayora.notification.alarm;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlarmMathTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    /** A Saturday. */
    private static final LocalDate SAT = LocalDate.of(2026, 12, 19);

    private static Instant at(LocalDate d, int h, int m) {
        return d.atTime(h, m).atZone(ZONE).toInstant();
    }

    @Test
    void ringsTodayOrTomorrowWhenItDoesNotRepeat() {
        assertThat(AlarmMath.next(LocalTime.of(7, 0), 0, at(SAT, 6, 0), ZONE)).isEqualTo(at(SAT, 7, 0));
        assertThat(AlarmMath.next(LocalTime.of(7, 0), 0, at(SAT, 7, 0), ZONE)).isEqualTo(at(SAT.plusDays(1), 7, 0));
    }

    @Test
    void repeatingAlarmSkipsToTheNextChosenDay() {
        int weekdays = AlarmMath.mask(List.of(1, 2, 3, 4, 5));
        assertThat(AlarmMath.next(LocalTime.of(6, 30), weekdays, at(SAT, 5, 0), ZONE)).isEqualTo(at(SAT.plusDays(2), 6, 30));
        // only Saturdays, and today's time is over: exactly one week later
        assertThat(AlarmMath.next(LocalTime.of(6, 30), AlarmMath.mask(List.of(6)), at(SAT, 6, 30), ZONE))
                .isEqualTo(at(SAT.plusDays(7), 6, 30));
        assertThat(AlarmMath.days(weekdays)).containsExactly(1, 2, 3, 4, 5);
    }
}
