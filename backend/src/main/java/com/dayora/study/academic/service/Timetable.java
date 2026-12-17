package com.dayora.study.academic.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Pure timetable maths: expanding weekly slots into dated classes and detecting clashes (E09-03). */
public final class Timetable {

    private Timetable() {
    }

    public record WeeklySlot(Object ref, int dayOfWeek, LocalTime start, LocalTime end) {
    }

    public record Occurrence(Object ref, LocalDate date, LocalTime start, LocalTime end) {
    }

    /** Every class between {@code from} and {@code to} (inclusive), limited to the semester dates. */
    public static List<Occurrence> occurrences(List<WeeklySlot> slots, LocalDate semesterStart, LocalDate semesterEnd,
                                               LocalDate from, LocalDate to) {
        LocalDate first = from.isAfter(semesterStart) ? from : semesterStart;
        LocalDate last = to.isBefore(semesterEnd) ? to : semesterEnd;
        List<Occurrence> out = new ArrayList<>();
        for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
            DayOfWeek dow = d.getDayOfWeek();
            for (WeeklySlot s : slots) {
                if (s.dayOfWeek() == dow.getValue()) {
                    out.add(new Occurrence(s.ref(), d, s.start(), s.end()));
                }
            }
        }
        out.sort(Comparator.comparing(Occurrence::date).thenComparing(Occurrence::start));
        return out;
    }

    /** True when two weekly slots are on the same day and their times overlap (touching ends do not clash). */
    public static boolean clash(int dayA, LocalTime startA, LocalTime endA, int dayB, LocalTime startB, LocalTime endB) {
        return dayA == dayB && startA.isBefore(endB) && startB.isBefore(endA);
    }

    /** Minutes of class in the list. */
    public static long minutes(List<Occurrence> list) {
        return list.stream().mapToLong(o -> java.time.Duration.between(o.start(), o.end()).toMinutes()).sum();
    }
}
