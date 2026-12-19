package com.dayora.calendar.event;

import java.util.UUID;

/** Something on a user's calendar was created, moved or deleted (live refresh, insight re-evaluation). */
public record CalendarChangedEvent(UUID userId) {
}
