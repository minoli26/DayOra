package com.dayora.work.time.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** A one-off work meeting with an optional link, location, notes and reminder (E16-01). */
@Getter
@Setter
@Entity
@Table(name = "meetings")
public class Meeting extends UserOwnedEntity {

    @Column(name = "project_id")
    private UUID projectId;

    @Column(nullable = false)
    private String title;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    private String location;

    private String link;

    private String notes;

    @Column(name = "reminder_minutes")
    private Integer reminderMinutes;

    @Column(name = "reminded_at")
    private Instant remindedAt;
}
