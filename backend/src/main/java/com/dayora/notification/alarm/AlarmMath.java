package com.dayora.notification.alarm;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** When an alarm rings next. Pure. */
final class AlarmMath {

    private AlarmMath() {
    }

    /** First moment strictly after {@code now}; a mask of 0 means any day. */
    static Instant next(LocalTime time, int mask, Instant now, ZoneId zone) {
        LocalDate day = now.atZone(zone).toLocalDate();
        for (int i = 0; i <= 7; i++, day = day.plusDays(1)) {
            Instant at = day.atTime(time).atZone(zone).toInstant();
            if (at.isAfter(now) && (mask == 0 || (mask & bit(day.getDayOfWeek().getValue())) != 0)) {
                return at;
            }
        }
        throw new IllegalStateException("No next alarm for mask " + mask);
    }

    static short mask(Collection<Integer> days) {
        int m = 0;
        for (int d : days) {
            m |= bit(d);
        }
        return (short) m;
    }

    static List<Integer> days(int mask) {
        List<Integer> out = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            if ((mask & bit(d)) != 0) {
                out.add(d);
            }
        }
        return out;
    }

    private static int bit(int isoDay) {
        return 1 << (isoDay - 1);
    }
}
