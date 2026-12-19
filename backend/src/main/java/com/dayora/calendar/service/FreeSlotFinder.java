package com.dayora.calendar.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure free-time maths (E18-05, E18-07). Finds the gaps between busy intervals inside the user's waking hours
 * (sleep window excluded), keeping a buffer around every busy block. The Auto Study Scheduler (E24) and the
 * alternative-slot suggestions use it.
 */
public final class FreeSlotFinder {

    private FreeSlotFinder() {
    }

    /** A busy or free interval [start, end). */
    public record Interval(Instant start, Instant end) {
        public Interval {
            if (end.isBefore(start)) {
                throw new IllegalArgumentException("end before start");
            }
        }

        public long minutes() {
            return Duration.between(start, end).toMinutes();
        }

        public boolean overlaps(Interval o) {
            return start.isBefore(o.end) && o.start.isBefore(end);
        }
    }

    /** Waking hours of a day: from wake-up time until bedtime (bedtime after midnight is allowed). */
    public record WakingHours(LocalTime wake, LocalTime sleep) {
        public static final WakingHours DEFAULT = new WakingHours(LocalTime.of(6, 0), LocalTime.of(23, 0));

        /** The sleep window from the profile is {@code sleepStart} (bedtime) to {@code sleepEnd} (wake-up). */
        public static WakingHours fromSleepWindow(LocalTime sleepStart, LocalTime sleepEnd) {
            if (sleepStart == null || sleepEnd == null || sleepStart.equals(sleepEnd)) {
                return DEFAULT;
            }
            return new WakingHours(sleepEnd, sleepStart);
        }

        Interval on(LocalDate date, ZoneId zone) {
            Instant s = date.atTime(wake).atZone(zone).toInstant();
            LocalDate endDay = sleep.isAfter(wake) ? date : date.plusDays(1);
            return new Interval(s, endDay.atTime(sleep).atZone(zone).toInstant());
        }
    }

    /**
     * Free intervals of at least {@code minLength} on every day from {@code from} to {@code to} (inclusive).
     *
     * @param busy      occupied intervals, in any order, may overlap
     * @param buffer    gap kept before and after each busy interval
     * @param notBefore free time before this instant is ignored (usually "now")
     */
    public static List<Interval> find(List<Interval> busy, LocalDate from, LocalDate to, WakingHours hours,
                                      ZoneId zone, Duration buffer, Duration minLength, Instant notBefore) {
        List<Interval> blocked = merge(busy.stream()
                .map(b -> new Interval(b.start().minus(buffer), b.end().plus(buffer))).toList());
        List<Interval> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Interval window = hours.on(d, zone);
            Instant cursor = notBefore != null && notBefore.isAfter(window.start()) ? notBefore : window.start();
            for (Interval b : blocked) {
                if (!b.end().isAfter(cursor) || !b.start().isBefore(window.end())) {
                    continue;
                }
                addIfLongEnough(out, cursor, b.start().isBefore(window.end()) ? b.start() : window.end(), minLength);
                if (b.end().isAfter(cursor)) {
                    cursor = b.end();
                }
            }
            addIfLongEnough(out, cursor, window.end(), minLength);
        }
        return out;
    }

    /**
     * Up to {@code count} start times for a block of {@code length}, nearest to {@code preferred} first. Slots
     * start on a {@code stepMinutes} grid and never overlap each other.
     */
    public static List<Interval> nearest(List<Interval> free, Instant preferred, Duration length, int count,
                                         int stepMinutes) {
        List<Interval> candidates = new ArrayList<>();
        long step = Duration.ofMinutes(stepMinutes).toSeconds();
        for (Interval f : free) {
            if (f.minutes() < length.toMinutes()) {
                continue;
            }
            Instant latest = f.end().minus(length);
            Instant earliest = roundUp(f.start(), step);
            if (earliest.isAfter(latest)) {
                continue;
            }
            // the start closest to the preferred time that still fits in this gap
            Instant best = preferred.isBefore(earliest) ? earliest : preferred.isAfter(latest) ? latest : preferred;
            best = roundUp(best, step);
            if (best.isAfter(latest)) {
                // the gap ends off-grid: take the last grid start that still fits
                Instant down = roundDown(latest, step);
                best = down.isBefore(earliest) ? earliest : down;
            }
            candidates.add(new Interval(best, best.plus(length)));
            candidates.add(new Interval(earliest, earliest.plus(length)));
        }
        candidates.sort(Comparator.comparingLong(
                (Interval c) -> Math.abs(Duration.between(preferred, c.start()).toSeconds()))
                .thenComparing(Interval::start));
        List<Interval> picked = new ArrayList<>();
        for (Interval c : candidates) {
            if (picked.size() >= count) {
                break;
            }
            if (picked.stream().noneMatch(p -> p.overlaps(c))) {
                picked.add(c);
            }
        }
        return picked;
    }

    /** Sorts and joins overlapping or touching intervals. */
    public static List<Interval> merge(List<Interval> list) {
        List<Interval> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparing(Interval::start));
        List<Interval> out = new ArrayList<>();
        for (Interval i : sorted) {
            if (!out.isEmpty() && !i.start().isAfter(out.get(out.size() - 1).end())) {
                Interval last = out.remove(out.size() - 1);
                out.add(new Interval(last.start(), i.end().isAfter(last.end()) ? i.end() : last.end()));
            } else {
                out.add(i);
            }
        }
        return out;
    }

    private static void addIfLongEnough(List<Interval> out, Instant s, Instant e, Duration min) {
        if (e.isAfter(s) && Duration.between(s, e).compareTo(min) >= 0) {
            out.add(new Interval(s, e));
        }
    }

    private static Instant roundDown(Instant t, long stepSeconds) {
        return Instant.ofEpochSecond(t.getEpochSecond() - Math.floorMod(t.getEpochSecond(), stepSeconds));
    }

    private static Instant roundUp(Instant t, long stepSeconds) {
        long rem = Math.floorMod(t.getEpochSecond(), stepSeconds);
        return rem == 0 && t.getNano() == 0 ? t : Instant.ofEpochSecond(t.getEpochSecond() - rem + stepSeconds);
    }
}
