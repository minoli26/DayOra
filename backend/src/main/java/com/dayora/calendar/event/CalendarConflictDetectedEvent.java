package com.dayora.calendar.event;

import com.dayora.calendar.model.CalendarItem;

import java.util.UUID;

/**
 * Two blocking items overlap (E18-06). Published once per pair; the insight engine (E21) turns it into a
 * CALENDAR_CONFLICT insight with suggested free slots.
 */
public record CalendarConflictDetectedEvent(UUID userId, CalendarItem first, CalendarItem second,
                                            long overlapMinutes) {
}
