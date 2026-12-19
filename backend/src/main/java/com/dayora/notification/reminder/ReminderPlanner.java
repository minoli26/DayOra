package com.dayora.notification.reminder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Decides which occurrence a reminder waits for. Pure, so every case is unit-tested. */
final class ReminderPlanner {

    private ReminderPlanner() {
    }

    record Armed(Instant eventAt, Instant fireAt) {
    }

    /**
     * The first future occurrence that has not been announced yet.
     *
     * @param starts    event times in ascending order
     * @param lastEvent the occurrence already announced, or null
     * @param allowLate the item was moved closer than the offset: fire now instead of staying silent
     */
    static Optional<Armed> next(List<Instant> starts, int offsetMinutes, Instant now, Instant lastEvent,
                                boolean allowLate) {
        for (Instant start : starts) {
            if (!start.isAfter(now) || start.equals(lastEvent)) {
                continue;
            }
            Instant fire = start.minus(Duration.ofMinutes(offsetMinutes));
            if (fire.isAfter(now)) {
                return Optional.of(new Armed(start, fire));
            }
            if (allowLate) {
                return Optional.of(new Armed(start, now));
            }
        }
        return Optional.empty();
    }

    /** "in 1 day", "in 30 minutes", "now". */
    static String lead(Instant now, Instant eventAt) {
        long m = Math.round(Duration.between(now, eventAt).toSeconds() / 60.0);
        if (m <= 0) {
            return "now";
        }
        if (m < 60) {
            return "in " + m + (m == 1 ? " minute" : " minutes");
        }
        if (m < 1440) {
            long h = Math.round(m / 60.0);
            return "in " + h + (h == 1 ? " hour" : " hours");
        }
        long d = Math.round(m / 1440.0);
        return "in " + d + (d == 1 ? " day" : " days");
    }
}
