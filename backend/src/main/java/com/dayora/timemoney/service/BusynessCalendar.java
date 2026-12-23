package com.dayora.timemoney.service;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.service.CalendarService;
import com.dayora.common.time.AppClock;
import com.dayora.timemoney.math.DayLoad;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Turns the unified calendar into one {@link DayLoad} per day, for past and future days (E25-01). */
@Component
public class BusynessCalendar {

    /** Things with a due date. */
    static final Set<SourceType> DEADLINES = EnumSet.of(SourceType.ASSIGNMENT, SourceType.EXAM, SourceType.WORK_TASK);
    /** Habits and money items do not make a day busy. */
    static final Set<SourceType> IGNORED = EnumSet.of(SourceType.ROUTINE, SourceType.BILL, SourceType.INCOME);
    private static final int CHUNK_DAYS = 84;

    private final CalendarService calendar;
    private final AppClock clock;

    public BusynessCalendar(CalendarService calendar, AppClock clock) {
        this.calendar = calendar;
        this.clock = clock;
    }

    /** Day loads from {@code from} to {@code to}, both included, in date order. */
    public List<DayLoad> loads(UUID userId, LocalDate from, LocalDate to) {
        List<CalendarItem> items = new ArrayList<>();
        for (LocalDate a = from; !a.isAfter(to); a = a.plusDays(CHUNK_DAYS + 1L)) {
            LocalDate b = a.plusDays(CHUNK_DAYS).isAfter(to) ? to : a.plusDays(CHUNK_DAYS);
            items.addAll(calendar.events(userId, a, b, false));
        }
        return loads(items, from, to, clock.zone());
    }

    /** Pure part, unit-tested. Items repeated in two chunks are counted once by their id. */
    static List<DayLoad> loads(List<CalendarItem> items, LocalDate from, LocalDate to, ZoneId zone) {
        Map<LocalDate, int[]> acc = new HashMap<>(); // scheduled, shift, today, soon, late
        Set<String> seen = new java.util.HashSet<>();
        for (CalendarItem i : items) {
            if (!seen.add(i.id()) || IGNORED.contains(i.sourceType())) {
                continue;
            }
            LocalDate day = i.start().atZone(zone).toLocalDate();
            if (DEADLINES.contains(i.sourceType())) {
                LocalDate dueDay = day; // deadlines sit on the calendar at their due time
                acc.computeIfAbsent(dueDay, k -> new int[5])[2]++;
                acc.computeIfAbsent(dueDay.minusDays(1), k -> new int[5])[3]++;
                acc.computeIfAbsent(dueDay.minusDays(2), k -> new int[5])[3]++;
            }
            if (!i.blocking() || i.allDay() || i.end() == null) {
                continue;
            }
            int minutes = (int) Math.min(Duration.between(i.start(), i.end()).toMinutes(), 16 * 60);
            int[] a = acc.computeIfAbsent(day, k -> new int[5]);
            if (i.sourceType() == SourceType.SHIFT) {
                a[1] += minutes;
            } else {
                a[0] += minutes;
            }
            a[4] += lateMinutes(i.start(), i.end(), zone);
        }
        List<DayLoad> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            int[] a = acc.getOrDefault(d, new int[5]);
            out.add(new DayLoad(d, a[0], a[1], a[2], a[3], a[4]));
        }
        return out;
    }

    /** Minutes of [start, end) after 22:00 or before 06:00. */
    static int lateMinutes(Instant start, Instant end, ZoneId zone) {
        long late = 0;
        LocalDate d = start.atZone(zone).toLocalDate().minusDays(1);
        LocalDate last = end.atZone(zone).toLocalDate();
        for (; !d.isAfter(last); d = d.plusDays(1)) {
            Instant ns = d.atTime(LocalTime.of(22, 0)).atZone(zone).toInstant();
            Instant ne = d.plusDays(1).atTime(LocalTime.of(6, 0)).atZone(zone).toInstant();
            Instant a = start.isAfter(ns) ? start : ns;
            Instant b = end.isBefore(ne) ? end : ne;
            if (b.isAfter(a)) {
                late += Duration.between(a, b).toMinutes();
            }
        }
        return (int) late;
    }
}
