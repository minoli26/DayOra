package com.dayora.notification.reminder;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * "Tell me N minutes before" on a calendar item (E19-01). {@code itemId} is {@code TYPE:uuid} without a date, so a
 * reminder on a repeating item fires for every occurrence.
 */
@Getter
@Setter
@Entity
@Table(name = "reminders")
public class Reminder extends UserOwnedEntity {

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(nullable = false)
    private String title;

    @Column(name = "offset_minutes", nullable = false)
    private int offsetMinutes;

    /** The occurrence this reminder is armed for (or last fired for). */
    @Column(name = "event_at", nullable = false)
    private Instant eventAt;

    /** When it fires next; null = nothing to wait for. */
    @Column(name = "fire_at")
    private Instant fireAt;

    @Column(name = "last_event_at")
    private Instant lastEventAt;

    @Column(name = "snoozed_until")
    private Instant snoozedUntil;
}
