package com.dayora.calendar.domain;

import com.dayora.calendar.model.Category;
import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * An event the user adds straight to the calendar (a family visit, a doctor's appointment). It can repeat with
 * an RRULE; single occurrences can be moved or cancelled through {@link CalendarEventException}.
 */
@Getter
@Setter
@Entity
@Table(name = "calendar_events")
public class CalendarEvent extends UserOwnedEntity {

    @Column(nullable = false)
    private String title;

    private String notes;

    private String location;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "all_day", nullable = false)
    private boolean allDay;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category = Category.OTHER;

    private String color;

    /** RRULE subset, see {@code RecurrenceRule}; null = does not repeat. */
    private String recurrence;

    @Column(nullable = false)
    private boolean fixed;
}
