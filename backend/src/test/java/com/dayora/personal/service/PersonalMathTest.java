package com.dayora.personal.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PersonalMathTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14); // Monday

    @Test
    void currentStreakEndsTodayOrYesterday() {
        List<LocalDate> run = List.of(TODAY.minusDays(3), TODAY.minusDays(2), TODAY.minusDays(1));
        assertThat(PersonalMath.streaks(run, TODAY)).isEqualTo(new PersonalMath.Streaks(3, 3));
        assertThat(PersonalMath.streaks(List.of(TODAY.minusDays(2), TODAY.minusDays(3)), TODAY).current()).isZero();
        assertThat(PersonalMath.streaks(List.of(TODAY, TODAY.minusDays(1)), TODAY).current()).isEqualTo(2);
        assertThat(PersonalMath.streaks(List.of(), TODAY)).isEqualTo(new PersonalMath.Streaks(0, 0));
    }

    @Test
    void bestStreakIsTheLongestRunAndIgnoresTheFuture() {
        List<LocalDate> days = List.of(TODAY.minusDays(20), TODAY.minusDays(19), TODAY.minusDays(18), TODAY.minusDays(17),
                TODAY.minusDays(5), TODAY, TODAY.plusDays(1), TODAY.plusDays(2), TODAY.plusDays(3), TODAY.plusDays(4));
        assertThat(PersonalMath.streaks(days, TODAY)).isEqualTo(new PersonalMath.Streaks(1, 4));
    }

    @Test
    void scheduledDaysFollowTheMask() {
        short weekdays = PersonalMath.mask(List.of(1, 2, 3, 4, 5));
        assertThat(PersonalMath.scheduledDays(weekdays, TODAY, TODAY.plusDays(13))).isEqualTo(10);
        assertThat(PersonalMath.days(weekdays)).containsExactly(1, 2, 3, 4, 5);
        assertThat(PersonalMath.onDay(weekdays, TODAY.plusDays(5))).isFalse();
        assertThat(PersonalMath.percent(2, 3)).isEqualTo(67);
        assertThat(PersonalMath.percent(1, 0)).isZero();
    }
}
