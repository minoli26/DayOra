package com.dayora.study.planner.engine;

import java.time.LocalTime;
import java.util.Set;

/**
 * Soft constraints and limits of the scheduler (E24-03).
 *
 * @param windows         times of day the user likes to study
 * @param maxMinutesPerDay hard limit of planned study per day, other study sessions included
 * @param blockMinutes    length of one study block
 * @param breakMinutes    free time kept before and after every block
 */
public record Preferences(Set<Window> windows, int maxMinutesPerDay, int blockMinutes, int breakMinutes,
                          boolean includeWeekends) {

    public static final Preferences DEFAULT = new Preferences(Set.of(Window.EVENING), 180, 60, 15, true);

    /** Parts of the day, the same names as the preferred study time in the profile. */
    public enum Window {
        MORNING(LocalTime.of(6, 0), LocalTime.of(12, 0)),
        AFTERNOON(LocalTime.of(12, 0), LocalTime.of(17, 0)),
        EVENING(LocalTime.of(17, 0), LocalTime.of(21, 0)),
        NIGHT(LocalTime.of(21, 0), LocalTime.MAX);

        private final LocalTime from;
        private final LocalTime to;

        Window(LocalTime from, LocalTime to) {
            this.from = from;
            this.to = to;
        }

        public boolean contains(LocalTime t) {
            return !t.isBefore(from) && t.isBefore(to);
        }

        public static Window of(LocalTime t) {
            for (Window w : values()) {
                if (w.contains(t)) {
                    return w;
                }
            }
            return NIGHT; // after midnight
        }
    }
}
