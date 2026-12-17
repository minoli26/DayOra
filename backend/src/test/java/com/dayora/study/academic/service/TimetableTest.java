package com.dayora.study.academic.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TimetableTest {

    private static final LocalTime T8 = LocalTime.of(8, 30);
    private static final LocalTime T10 = LocalTime.of(10, 30);

    @Test
    void weeklySlotsRepeatOnlyInsideTheSemester() {
        // Semester Mon 7 Sep - Fri 18 Sep 2026; Monday and Wednesday classes.
        List<Timetable.WeeklySlot> slots = List.of(new Timetable.WeeklySlot("mon", 1, T8, T10),
                new Timetable.WeeklySlot("wed", 3, LocalTime.of(13, 0), LocalTime.of(15, 0)));
        List<Timetable.Occurrence> list = Timetable.occurrences(slots, LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 9, 18), LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));
        assertThat(list).extracting(Timetable.Occurrence::date).containsExactly(LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 9, 9), LocalDate.of(2026, 9, 14), LocalDate.of(2026, 9, 16));
        assertThat(Timetable.minutes(list)).isEqualTo(4 * 120);
    }

    @Test
    void sameDayIsSortedByStartTime() {
        List<Timetable.WeeklySlot> slots = List.of(new Timetable.WeeklySlot("late", 2, LocalTime.of(14, 0),
                LocalTime.of(15, 0)), new Timetable.WeeklySlot("early", 2, T8, T10));
        List<Timetable.Occurrence> list = Timetable.occurrences(slots, LocalDate.of(2026, 9, 7),
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 9, 8), LocalDate.of(2026, 9, 8));
        assertThat(list).extracting(Timetable.Occurrence::ref).containsExactly("early", "late");
    }

    @Test
    void clashNeedsTheSameDayAndOverlappingTimes() {
        assertThat(Timetable.clash(1, T8, T10, 1, LocalTime.of(10, 0), LocalTime.of(11, 0))).isTrue();
        assertThat(Timetable.clash(1, T8, T10, 1, T10, LocalTime.of(12, 0))).isFalse();   // back to back
        assertThat(Timetable.clash(1, T8, T10, 2, T8, T10)).isFalse();
    }
}
