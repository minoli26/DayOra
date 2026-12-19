package com.dayora.calendar.service;

import com.dayora.common.exception.BadRequestException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A small, tested subset of the iCalendar RRULE (RFC 5545) used by custom calendar events (E18-01):
 * {@code FREQ=DAILY|WEEKLY|MONTHLY}, {@code INTERVAL}, {@code BYDAY} (weekly), {@code COUNT} and {@code UNTIL}
 * (a date, {@code yyyy-MM-dd} or {@code yyyyMMdd}). Example: {@code FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE;COUNT=10}.
 */
public record RecurrenceRule(Freq freq, int interval, Set<DayOfWeek> byDay, Integer count, LocalDate until) {

    public enum Freq { DAILY, WEEKLY, MONTHLY }

    /** Upper bound so a rule without COUNT/UNTIL can never loop forever. */
    private static final int MAX_STEPS = 5000;

    private static final Map<String, DayOfWeek> DAYS = Map.of("MO", DayOfWeek.MONDAY, "TU", DayOfWeek.TUESDAY,
            "WE", DayOfWeek.WEDNESDAY, "TH", DayOfWeek.THURSDAY, "FR", DayOfWeek.FRIDAY, "SA", DayOfWeek.SATURDAY,
            "SU", DayOfWeek.SUNDAY);

    public RecurrenceRule {
        if (interval < 1 || interval > 99) {
            throw new BadRequestException("BAD_RRULE", "INTERVAL must be between 1 and 99");
        }
        if (count != null && (count < 1 || count > 1000)) {
            throw new BadRequestException("BAD_RRULE", "COUNT must be between 1 and 1000");
        }
        byDay = byDay == null || byDay.isEmpty() ? Set.of() : Set.copyOf(byDay);
    }

    /** Parses a rule; {@code null} or blank means "does not repeat". */
    public static RecurrenceRule parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Map<String, String> parts = new LinkedHashMap<>();
        for (String p : text.trim().toUpperCase(Locale.ROOT).replaceFirst("^RRULE:", "").split(";")) {
            if (p.isBlank()) {
                continue;
            }
            String[] kv = p.split("=", 2);
            if (kv.length != 2 || kv[1].isBlank()) {
                throw new BadRequestException("BAD_RRULE", "Repeat rule part '" + p + "' is not KEY=VALUE");
            }
            parts.put(kv[0].trim(), kv[1].trim());
        }
        Freq freq;
        try {
            freq = Freq.valueOf(parts.getOrDefault("FREQ", ""));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("BAD_RRULE", "FREQ must be DAILY, WEEKLY or MONTHLY");
        }
        int interval = parseInt(parts.getOrDefault("INTERVAL", "1"), "INTERVAL");
        Integer count = parts.containsKey("COUNT") ? parseInt(parts.get("COUNT"), "COUNT") : null;
        LocalDate until = parts.containsKey("UNTIL") ? parseDate(parts.get("UNTIL")) : null;
        Set<DayOfWeek> byDay = EnumSet.noneOf(DayOfWeek.class);
        if (parts.containsKey("BYDAY")) {
            for (String d : parts.get("BYDAY").split(",")) {
                DayOfWeek dow = DAYS.get(d.trim());
                if (dow == null) {
                    throw new BadRequestException("BAD_RRULE", "BYDAY uses MO,TU,WE,TH,FR,SA,SU");
                }
                byDay.add(dow);
            }
        }
        for (String key : parts.keySet()) {
            if (!Set.of("FREQ", "INTERVAL", "COUNT", "UNTIL", "BYDAY").contains(key)) {
                throw new BadRequestException("BAD_RRULE", "Repeat rule part " + key + " is not supported");
            }
        }
        if (count != null && until != null) {
            throw new BadRequestException("BAD_RRULE", "Use COUNT or UNTIL, not both");
        }
        return new RecurrenceRule(freq, interval, byDay, count, until);
    }

    /** Canonical text form, stored in the database. */
    public String format() {
        StringBuilder sb = new StringBuilder("FREQ=").append(freq);
        if (interval != 1) {
            sb.append(";INTERVAL=").append(interval);
        }
        if (!byDay.isEmpty()) {
            sb.append(";BYDAY=").append(byDay.stream().sorted()
                    .map(d -> d.name().substring(0, 2)).collect(Collectors.joining(",")));
        }
        if (count != null) {
            sb.append(";COUNT=").append(count);
        }
        if (until != null) {
            sb.append(";UNTIL=").append(until);
        }
        return sb.toString();
    }

    /**
     * Start dates of every occurrence between {@code from} and {@code to} (both inclusive). The first occurrence
     * is {@code start} itself (RFC 5545: DTSTART is always the first instance).
     */
    public List<LocalDate> occurrences(LocalDate start, LocalDate from, LocalDate to) {
        List<LocalDate> out = new ArrayList<>();
        int produced = 0;
        LocalDate last = until == null ? to : (until.isBefore(to) ? until : to);
        for (int step = 0; step < MAX_STEPS; step++) {
            List<LocalDate> batch = batch(start, step);
            boolean pastEnd = false;
            for (LocalDate d : batch) {
                if (d.isBefore(start)) {
                    continue;
                }
                if (d.isAfter(last) || (count != null && produced >= count)) {
                    pastEnd = true;
                    break;
                }
                produced++;
                if (!d.isBefore(from)) {
                    out.add(d);
                }
            }
            if (pastEnd) {
                break;
            }
        }
        return out;
    }

    /** True when {@code date} is one of the occurrence dates. */
    public boolean occursOn(LocalDate start, LocalDate date) {
        return occurrences(start, date, date).contains(date);
    }

    /** Candidate dates of the n-th period, in order. */
    private List<LocalDate> batch(LocalDate start, int n) {
        return switch (freq) {
            case DAILY -> List.of(start.plusDays((long) n * interval));
            case MONTHLY -> {
                LocalDate month = start.withDayOfMonth(1).plusMonths((long) n * interval);
                yield start.getDayOfMonth() <= month.lengthOfMonth()
                        ? List.of(month.withDayOfMonth(start.getDayOfMonth())) : List.of();
            }
            case WEEKLY -> {
                LocalDate weekStart = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        .plusWeeks((long) n * interval);
                Set<DayOfWeek> days = byDay.isEmpty() ? Set.of(start.getDayOfWeek()) : byDay;
                yield days.stream().sorted().map(d -> weekStart.plusDays(d.getValue() - 1L)).toList();
            }
        };
    }

    private static int parseInt(String v, String key) {
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new BadRequestException("BAD_RRULE", key + " must be a number");
        }
    }

    private static LocalDate parseDate(String v) {
        String s = v.length() >= 8 && !v.contains("-") ? v.substring(0, 4) + "-" + v.substring(4, 6) + "-"
                + v.substring(6, 8) : v.length() > 10 ? v.substring(0, 10) : v;
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("BAD_RRULE", "UNTIL must be a date like 2027-03-31");
        }
    }
}
