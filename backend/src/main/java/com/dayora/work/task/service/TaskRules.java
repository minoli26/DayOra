package com.dayora.work.task.service;

import com.dayora.work.task.domain.WorkTask;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Pure rules for work tasks: Eisenhower quadrant, overdue and tag clean-up (E15-01, E15-05). */
public final class TaskRules {

    public enum Quadrant { DO, SCHEDULE, DELEGATE, ELIMINATE }

    /** A task with no explicit urgent flag becomes urgent once it is due within this window. */
    public static final Duration AUTO_URGENT_WINDOW = Duration.ofDays(2);
    public static final int MAX_TAGS = 10;
    public static final int MAX_TAG_LENGTH = 30;

    private TaskRules() {
    }

    public static boolean urgent(Boolean urgent, Instant dueAt, Instant now) {
        if (urgent != null) {
            return urgent;
        }
        return dueAt != null && !dueAt.isAfter(now.plus(AUTO_URGENT_WINDOW));
    }

    public static Quadrant quadrant(boolean important, boolean urgent) {
        if (important) {
            return urgent ? Quadrant.DO : Quadrant.SCHEDULE;
        }
        return urgent ? Quadrant.DELEGATE : Quadrant.ELIMINATE;
    }

    public static boolean importantOf(Quadrant q) {
        return q == Quadrant.DO || q == Quadrant.SCHEDULE;
    }

    public static boolean urgentOf(Quadrant q) {
        return q == Quadrant.DO || q == Quadrant.DELEGATE;
    }

    public static boolean overdue(WorkTask.Status status, Instant dueAt, Instant now) {
        return status != WorkTask.Status.DONE && dueAt != null && dueAt.isBefore(now);
    }

    /** Trims, lower-cases, drops a leading '#', removes blanks and duplicates. */
    public static Set<String> tags(Collection<String> raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw == null) {
            return out;
        }
        for (String t : raw) {
            if (t == null) {
                continue;
            }
            String s = t.trim().toLowerCase(Locale.ROOT);
            if (s.startsWith("#")) {
                s = s.substring(1).trim();
            }
            if (!s.isEmpty()) {
                out.add(s.length() > MAX_TAG_LENGTH ? s.substring(0, MAX_TAG_LENGTH) : s);
            }
        }
        return out;
    }

    /** Percentage of done tasks, 0 when there are none. */
    public static int progress(long done, long total) {
        return total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
    }
}
