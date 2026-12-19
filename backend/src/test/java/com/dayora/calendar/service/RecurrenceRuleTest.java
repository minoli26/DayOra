package com.dayora.calendar.service;

import com.dayora.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecurrenceRuleTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 7);

    @Test
    void parsesAndFormatsRoundTrip() {
        RecurrenceRule r = RecurrenceRule.parse("RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE;COUNT=6");
        assertThat(r.freq()).isEqualTo(RecurrenceRule.Freq.WEEKLY);
        assertThat(r.interval()).isEqualTo(2);
        assertThat(r.byDay()).containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        assertThat(RecurrenceRule.parse(r.format())).isEqualTo(r);
        assertThat(RecurrenceRule.parse(null)).isNull();
        assertThat(RecurrenceRule.parse("  ")).isNull();
    }

    @Test
    void rejectsBadRules() {
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=YEARLY")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=DAILY;COUNT=2;UNTIL=20270101"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=DAILY;INTERVAL=0")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=WEEKLY;BYDAY=XX")).isInstanceOf(BadRequestException.class);
    }

    @Test
    void dailyWithCountStopsAfterCount() {
        RecurrenceRule r = RecurrenceRule.parse("FREQ=DAILY;COUNT=3");
        assertThat(r.occurrences(MON, MON.minusDays(5), MON.plusDays(30)))
                .containsExactly(MON, MON.plusDays(1), MON.plusDays(2));
    }

    @Test
    void countIncludesOccurrencesBeforeTheWindow() {
        RecurrenceRule r = RecurrenceRule.parse("FREQ=DAILY;COUNT=3");
        assertThat(r.occurrences(MON, MON.plusDays(2), MON.plusDays(10))).containsExactly(MON.plusDays(2));
    }

    @Test
    void weeklyByDayEveryOtherWeek() {
        RecurrenceRule r = RecurrenceRule.parse("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,TH");
        assertThat(r.occurrences(MON, MON, MON.plusDays(20)))
                .containsExactly(MON, MON.plusDays(3), MON.plusDays(14), MON.plusDays(17));
    }

    @Test
    void weeklyWithoutByDayUsesStartWeekday() {
        RecurrenceRule r = new RecurrenceRule(RecurrenceRule.Freq.WEEKLY, 1, Set.of(), null, MON.plusDays(14));
        assertThat(r.occurrences(MON, MON, MON.plusDays(60)))
                .containsExactly(MON, MON.plusDays(7), MON.plusDays(14));
    }

    @Test
    void monthlySkipsMonthsWithoutTheDay() {
        LocalDate jan31 = LocalDate.of(2027, 1, 31);
        RecurrenceRule r = RecurrenceRule.parse("FREQ=MONTHLY");
        assertThat(r.occurrences(jan31, jan31, LocalDate.of(2027, 5, 31)))
                .containsExactly(jan31, LocalDate.of(2027, 3, 31), LocalDate.of(2027, 5, 31));
    }

    @Test
    void occursOn() {
        RecurrenceRule r = RecurrenceRule.parse("FREQ=WEEKLY;BYDAY=TU");
        LocalDate tue = MON.plusDays(1);
        assertThat(r.occursOn(tue, tue.plusWeeks(5))).isTrue();
        assertThat(r.occursOn(tue, tue.plusDays(1))).isFalse();
        assertThat(r.occursOn(tue, tue.minusWeeks(1))).isFalse();
    }
}
