package com.dayora.notification.prefs;

import java.time.LocalTime;

/** A daily quiet window; it may cross midnight (23:00 - 06:00). The end is exclusive. */
public record QuietHours(boolean enabled, LocalTime start, LocalTime end) {

    public static final LocalTime DEFAULT_START = LocalTime.of(23, 0);
    public static final LocalTime DEFAULT_END = LocalTime.of(6, 0);

    public boolean covers(LocalTime time) {
        if (!enabled || start.equals(end)) {
            return false;
        }
        return start.isBefore(end)
                ? !time.isBefore(start) && time.isBefore(end)
                : !time.isBefore(start) || time.isBefore(end);
    }
}
