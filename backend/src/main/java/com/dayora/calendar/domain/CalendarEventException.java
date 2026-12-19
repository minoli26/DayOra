package com.dayora.calendar.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One occurrence of a repeating event that was moved ("this event only") or cancelled. */
@Getter
@Setter
@Entity
@Table(name = "calendar_event_exceptions")
public class CalendarEventException extends UserOwnedEntity {

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    /** Date of the original occurrence. */
    @Column(name = "occurrence_date", nullable = false)
    private LocalDate occurrenceDate;

    @Column(nullable = false)
    private boolean cancelled;

    @Column(name = "new_start")
    private Instant newStart;

    @Column(name = "new_end")
    private Instant newEnd;
}
