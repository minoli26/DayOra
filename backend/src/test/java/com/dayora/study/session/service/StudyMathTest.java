package com.dayora.study.session.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StudyMathTest {

    private final LocalDate today = LocalDate.of(2026, 12, 16);

    @Test
    void streakCountsBackFromTodayOrYesterday() {
        assertThat(StudyMath.streak(Set.of(today, today.minusDays(1), today.minusDays(2)), today)).isEqualTo(3);
        assertThat(StudyMath.streak(Set.of(today.minusDays(1), today.minusDays(2)), today)).isEqualTo(2);
        assertThat(StudyMath.streak(Set.of(today.minusDays(2)), today)).isZero();
        assertThat(StudyMath.streak(Set.of(), today)).isZero();
    }

    @Test
    void averagesAndCompletion() {
        assertThat(StudyMath.averageFocus(Arrays.asList((short) 4, (short) 5, null, (short) 3))).isEqualTo(4.0);
        assertThat(StudyMath.averageFocus(Arrays.asList((Short) null))).isNull();
        assertThat(StudyMath.completion(120, 90)).isEqualTo(75);
        assertThat(StudyMath.completion(0, 90)).isZero();
        assertThat(StudyMath.weekStart(today)).isEqualTo(LocalDate.of(2026, 12, 14));
    }

    @Test
    void hoursLabel() {
        assertThat(StudyModuleSummary.hours(45)).isEqualTo("45 min");
        assertThat(StudyModuleSummary.hours(150)).isEqualTo("2.5 h");
    }
}
