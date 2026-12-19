package com.dayora.calendar.model;

import java.time.Instant;
import java.util.UUID;

/**
 * One entry on the unified timeline (E18-01). Lectures, shifts, meetings, deadlines, study sessions, routines,
 * bills and the user's own events are all mapped to this shape, so every module shares one calendar.
 *
 * @param id         stable id: {@code <TYPE>:<sourceId>} plus {@code @<yyyy-MM-dd>} for an occurrence of a
 *                   repeating item
 * @param sourceType which module the item comes from
 * @param sourceId   id of the row in that module (lecture slot, shift, bill instance ...)
 * @param end        same as {@code start} for deadlines (a point in time)
 * @param fixed      lectures, exams and fixed shifts: protected from drag-and-drop unless confirmed
 * @param recurring  the item repeats (lecture slot, shift, routine, repeating custom event)
 * @param movable    the item can be rescheduled from the calendar
 * @param blocking   the item occupies time (counts for conflicts and free slots); false for deadlines,
 *                   bills and all-day items
 */
public record CalendarItem(
        String id,
        SourceType sourceType,
        UUID sourceId,
        String title,
        Instant start,
        Instant end,
        boolean allDay,
        Category category,
        String color,
        boolean fixed,
        boolean recurring,
        boolean movable,
        boolean blocking,
        String location,
        String link,
        UUID moduleId,
        String detail) {

    public long minutes() {
        return java.time.Duration.between(start, end).toMinutes();
    }

    /** Builds the stable id of an item, adding the date for occurrences of a repeating item. */
    public static String idOf(SourceType type, UUID sourceId, java.time.LocalDate occurrence) {
        return type.name() + ":" + sourceId + (occurrence == null ? "" : "@" + occurrence);
    }
}
