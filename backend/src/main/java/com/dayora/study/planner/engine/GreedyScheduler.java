package com.dayora.study.planner.engine;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Places study blocks into free time (E24-02, E24-03). Pure: everything it needs is passed in, so it is fast and
 * easy to test.
 * <p>
 * Greedy, one block at a time: the next block goes to the item with the highest
 * {@code key = P x (1 - r) + 100 x r}, where P is the {@link StudyPriority} score and r the deadline pressure: work
 * left divided by the study time still possible before the deadline (at most 1). With time to spare the key is the
 * priority; an item that needs every remaining chance (r = 1) goes next. So the most important item leads, but an item that is running out of time is not
 * starved by a more important one due later. For every block it tries each quarter hour inside the free
 * intervals and keeps the start with the lowest penalty. When no full block fits any more, shorter ones (down to
 * 30 minutes) are tried before the rest is reported as not planned.
 * <p>
 * <b>Hard constraints</b> (a start is never used when one fails): inside free time (lectures, shifts, meetings,
 * routines, other events and the sleep window are already removed by the calendar), ends before the deadline,
 * does not cross midnight, the day stays under the daily maximum, weekends only when allowed, a break before and
 * after every block.
 * <p>
 * <b>Soft constraints</b> (penalties, lower is better):
 * <pre>
 *   +3    outside the preferred study windows
 *   +4    ends after 22:30 (+1 only, when night is a preferred window)
 *   +1.5  the same item already has a block that day (spreads work over days)
 *   +2 x  share of the daily maximum already used that day (balances days)
 *   +2 x  how far towards the deadline the block is (finish early, keep a reserve)
 *   +1.5  on the day of the deadline
 * </pre>
 */
public final class GreedyScheduler {

    static final int STEP_MINUTES = 15;
    /** Study time shorter than this is not worth a block of its own, unless that is all the work left. */
    static final int SHORTEST_MINUTES = 30;
    static final LocalTime LATE = LocalTime.of(22, 30);

    private GreedyScheduler() {
    }

    public record Slot(Instant start, Instant end) {
    }

    public record Placed(StudyItem item, Instant start, Instant end, double priority, double penalty,
                         String reason) {

        public int minutes() {
            return (int) Duration.between(start, end).toMinutes();
        }
    }

    /** Study time that did not fit before the deadline. */
    public record Shortfall(StudyItem item, int minutes) {
    }

    public record Plan(List<Placed> blocks, List<Shortfall> unscheduled) {
    }

    /**
     * @param free         free intervals, breaks around busy time already applied; not changed
     * @param existingLoad minutes of study already planned per day (locked blocks, other sessions)
     */
    public static Plan plan(List<StudyItem> items, List<Slot> free, Map<LocalDate, Integer> existingLoad,
                            Preferences prefs, ZoneId zone, Instant now) {
        List<Slot> slots = new ArrayList<>(free.stream().filter(s -> s.end().isAfter(now))
                .map(s -> s.start().isBefore(now) ? new Slot(now, s.end()) : s)
                .sorted(Comparator.comparing(Slot::start)).toList());
        Map<LocalDate, Integer> load = new HashMap<>(existingLoad);
        Map<UUID, Set<LocalDate>> itemDays = new HashMap<>();
        Map<UUID, Double> scores = new HashMap<>();
        items.forEach(i -> scores.put(i.id(), StudyPriority.score(i, now)));
        Map<UUID, Integer> left = new HashMap<>();
        items.stream().filter(i -> i.unplannedMinutes() > 0).forEach(i -> left.put(i.id(), i.unplannedMinutes()));
        Map<UUID, StudyItem> byId = new HashMap<>();
        items.forEach(i -> byId.put(i.id(), i));

        List<Placed> placed = new ArrayList<>();
        List<Shortfall> short_ = new ArrayList<>();
        while (!left.isEmpty()) {
            // the next block goes to the item with the highest priority plus deadline pressure
            StudyItem item = null;
            double bestKey = -1;
            double itemPressure = 0;
            for (UUID id : left.keySet()) {
                StudyItem i = byId.get(id);
                double pressure = pressure(left.get(id), i.deadline(), slots, load, prefs, zone);
                double key = scores.get(id) * (1 - pressure) + 100 * pressure;
                if (key > bestKey + 1e-9 || Math.abs(key - bestKey) <= 1e-9 && item != null
                        && i.deadline().isBefore(item.deadline())) {
                    item = i;
                    bestKey = key;
                    itemPressure = pressure;
                }
            }
            int remaining = left.get(item.id());
            int len = Math.min(prefs.blockMinutes(), roundUp(remaining));
            Candidate best = best(item, len, slots, load, itemDays.getOrDefault(item.id(), Set.of()), prefs,
                    zone, now);
            while (best == null && len - STEP_MINUTES >= SHORTEST_MINUTES) { // a shorter block is better than none
                len -= STEP_MINUTES;
                best = best(item, len, slots, load, itemDays.getOrDefault(item.id(), Set.of()), prefs, zone, now);
            }
            if (best == null) {
                short_.add(new Shortfall(item, remaining));
                left.remove(item.id());
                continue;
            }
            Instant end = best.start.plus(Duration.ofMinutes(len));
            LocalDate day = best.start.atZone(zone).toLocalDate();
            List<String> notes = new ArrayList<>(best.notes);
            if (itemPressure >= 0.5) {
                notes.addFirst("little time left before the deadline");
            }
            placed.add(new Placed(item, best.start, end, scores.get(item.id()), round(best.penalty),
                    reason(item, scores.get(item.id()), notes)));
            load.merge(day, len, Integer::sum);
            itemDays.computeIfAbsent(item.id(), k -> new HashSet<>()).add(day);
            take(slots, best.slot, best.start, end, prefs.breakMinutes());
            if (remaining - len <= 0) {
                left.remove(item.id());
            } else {
                left.put(item.id(), remaining - len);
            }
        }
        placed.sort(Comparator.comparing(Placed::start));
        return new Plan(placed, short_);
    }

    private record Candidate(Slot slot, Instant start, double penalty, List<String> notes) {
    }

    private static Candidate best(StudyItem item, int len, List<Slot> slots, Map<LocalDate, Integer> load,
                                  Set<LocalDate> daysOfItem, Preferences prefs, ZoneId zone, Instant now) {
        Duration length = Duration.ofMinutes(len);
        double span = Math.max(1, Duration.between(now, item.deadline()).toMinutes());
        LocalDate deadlineDay = item.deadline().atZone(zone).toLocalDate();
        Candidate best = null;
        for (Slot slot : slots) {
            if (!slot.start().isBefore(item.deadline())) {
                break; // sorted: every later slot is after the deadline too
            }
            for (Instant start = alignUp(slot.start(), zone); !start.plus(length).isAfter(slot.end());
                 start = start.plus(Duration.ofMinutes(STEP_MINUTES))) {
                Instant end = start.plus(length);
                if (end.isAfter(item.deadline())) {
                    break;
                }
                ZonedDateTime zs = start.atZone(zone);
                ZonedDateTime ze = end.atZone(zone);
                LocalDate day = zs.toLocalDate();
                if (!ze.toLocalDate().equals(day) && !ze.toLocalTime().equals(LocalTime.MIDNIGHT)) {
                    continue;
                }
                if (!prefs.includeWeekends()
                        && (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)) {
                    continue;
                }
                int used = load.getOrDefault(day, 0);
                if (used + len > prefs.maxMinutesPerDay()) {
                    continue;
                }
                List<String> notes = new ArrayList<>(3);
                double p = 0;
                boolean preferred = prefs.windows().contains(Preferences.Window.of(zs.toLocalTime()));
                if (preferred) {
                    notes.add("your preferred time");
                } else {
                    p += 3;
                }
                LocalTime endTime = ze.toLocalTime();
                if (endTime.isAfter(LATE) || endTime.equals(LocalTime.MIDNIGHT) || zs.toLocalTime().isBefore(LocalTime.of(5, 0))) {
                    p += prefs.windows().contains(Preferences.Window.NIGHT) ? 1 : 4;
                }
                if (daysOfItem.contains(day)) {
                    p += 1.5;
                }
                p += 2.0 * used / prefs.maxMinutesPerDay();
                p += 2.0 * Duration.between(now, start).toMinutes() / span;
                if (day.equals(deadlineDay)) {
                    p += 1.5;
                    notes.add("on the due date");
                }
                if (best == null || p < best.penalty - 1e-9) {
                    best = new Candidate(slot, start, p, notes);
                }
            }
        }
        return best;
    }

    /**
     * Work left divided by the study time still possible before the deadline, at most 1. Possible time per day is
     * the free time that day, but no more than the daily maximum minus the study already planned that day.
     * Near 1 the item needs almost every chance it has left, so it must not wait for items due later.
     */
    static double pressure(int leftMinutes, Instant deadline, List<Slot> slots, Map<LocalDate, Integer> load,
                           Preferences prefs, ZoneId zone) {
        Map<LocalDate, Long> freeByDay = new HashMap<>();
        for (Slot s : slots) {
            if (!s.start().isBefore(deadline)) {
                break;
            }
            Instant e = s.end().isAfter(deadline) ? deadline : s.end();
            LocalDate day = s.start().atZone(zone).toLocalDate();
            if (!prefs.includeWeekends()
                    && (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)) {
                continue;
            }
            freeByDay.merge(day, Duration.between(s.start(), e).toMinutes(), Long::sum);
        }
        long possible = 0;
        for (Map.Entry<LocalDate, Long> d : freeByDay.entrySet()) {
            possible += Math.min(d.getValue(), Math.max(0, prefs.maxMinutesPerDay() - load.getOrDefault(d.getKey(), 0)));
        }
        return possible <= 0 ? 1 : Math.min(1, (double) leftMinutes / possible);
    }

    /** Removes the block and its breaks from the free slot. */
    private static void take(List<Slot> slots, Slot slot, Instant start, Instant end, int breakMinutes) {
        int i = slots.indexOf(slot);
        slots.remove(i);
        Duration gap = Duration.ofMinutes(breakMinutes);
        Instant beforeEnd = start.minus(gap);
        Instant afterStart = end.plus(gap);
        List<Slot> parts = new ArrayList<>(2);
        if (beforeEnd.isAfter(slot.start())) {
            parts.add(new Slot(slot.start(), beforeEnd));
        }
        if (slot.end().isAfter(afterStart)) {
            parts.add(new Slot(afterStart, slot.end()));
        }
        slots.addAll(i, parts);
    }

    private static String reason(StudyItem item, double priority, List<String> notes) {
        StringBuilder b = new StringBuilder("Priority ").append(Math.round(priority));
        b.append(item.kind() == StudyItem.Kind.EXAM ? " · revision before the exam" : " · work on the assignment");
        notes.forEach(n -> b.append(" · ").append(n));
        return b.toString();
    }

    static Instant alignUp(Instant t, ZoneId zone) {
        ZonedDateTime z = t.atZone(zone).withSecond(0).withNano(0);
        if (z.toInstant().isBefore(t)) {
            z = z.plusMinutes(1);
        }
        int rest = z.getMinute() % STEP_MINUTES;
        return (rest == 0 ? z : z.plusMinutes(STEP_MINUTES - rest)).toInstant();
    }

    private static int roundUp(int minutes) {
        return Math.max(STEP_MINUTES, (minutes + STEP_MINUTES - 1) / STEP_MINUTES * STEP_MINUTES);
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
