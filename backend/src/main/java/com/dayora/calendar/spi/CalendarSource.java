package com.dayora.calendar.spi;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.common.exception.BadRequestException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Maps one module's data onto the unified calendar (E18-01). Each source reads through the owning module's
 * public service, never its repositories, so modules stay decoupled.
 */
public interface CalendarSource {

    /** The source types this bean produces (most produce one; bills produce BILL and INCOME). */
    Set<SourceType> types();

    /** Items that start or end between the two dates (inclusive, app time zone). */
    List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to);

    /**
     * Reschedules an item (E18-04). {@code occurrence} is the local date the item currently starts on (for a
     * repeating item, the dragged occurrence).
     * Sources that cannot be moved keep the default.
     */
    default void move(UUID userId, UUID sourceId, LocalDate occurrence, Instant newStart, Instant newEnd,
                      MoveScope scope) {
        throw new BadRequestException("NOT_MOVABLE", "This item can't be moved from the calendar.");
    }
}
