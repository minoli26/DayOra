package com.dayora.calendar.service;

import com.dayora.calendar.model.CalendarItem;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Interval-overlap checks for the unified calendar (E18-06). Only blocking items (timed lectures, shifts,
 * meetings, sessions, routines, custom events) can clash; deadlines and all-day bills cannot. Touching items
 * (one ends at 10:00, the next starts at 10:00) do not clash.
 */
public final class ConflictDetector {

    private ConflictDetector() {
    }

    public record Clash(CalendarItem first, CalendarItem second, long overlapMinutes) {
    }

    public static boolean overlaps(Instant aStart, Instant aEnd, Instant bStart, Instant bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    /** Blocking items that overlap [start, end), except the item with id {@code ignoreId}. */
    public static List<CalendarItem> overlapping(List<CalendarItem> items, Instant start, Instant end, String ignoreId) {
        return items.stream()
                .filter(CalendarItem::blocking)
                .filter(i -> ignoreId == null || !sameItem(i.id(), ignoreId))
                .filter(i -> overlaps(start, end, i.start(), i.end()))
                .sorted(Comparator.comparing(CalendarItem::start))
                .toList();
    }

    /** Every pair of overlapping blocking items, found with a sweep over items sorted by start time. */
    public static List<Clash> clashes(List<CalendarItem> items) {
        List<CalendarItem> sorted = items.stream().filter(CalendarItem::blocking)
                .sorted(Comparator.comparing(CalendarItem::start).thenComparing(CalendarItem::end)).toList();
        List<Clash> out = new ArrayList<>();
        List<CalendarItem> active = new ArrayList<>();
        for (CalendarItem item : sorted) {
            active.removeIf(a -> !a.end().isAfter(item.start()));
            for (CalendarItem a : active) {
                Instant s = item.start();
                Instant e = a.end().isBefore(item.end()) ? a.end() : item.end();
                out.add(new Clash(a, item, java.time.Duration.between(s, e).toMinutes()));
            }
            active.add(item);
        }
        return out;
    }

    /** "MEETING:abc" and "MEETING:abc@2026-12-18" refer to the same item when ignoring the dragged event. */
    static boolean sameItem(String id, String ignoreId) {
        return id.equals(ignoreId) || (!ignoreId.contains("@") && id.startsWith(ignoreId + "@"));
    }
}
