package com.dayora.work.time.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Logged work time; endedAt is null while the timer runs (E16-03). */
@Getter
@Setter
@Entity
@Table(name = "time_entries")
public class TimeEntry extends UserOwnedEntity {

    public enum Source { TIMER, MANUAL }

    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "project_id")
    private UUID projectId;

    private String description;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source = Source.TIMER;
}
