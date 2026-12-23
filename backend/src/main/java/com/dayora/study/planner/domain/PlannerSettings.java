package com.dayora.study.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

/** Preferences of the study planner (E24-03); one row per user. */
@Getter
@Setter
@Entity
@Table(name = "planner_settings")
@EntityListeners(AuditingEntityListener.class)
public class PlannerSettings {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    /** Comma separated window names, e.g. "MORNING,EVENING". */
    @Column(name = "preferred_windows", nullable = false)
    private String preferredWindows = "EVENING";

    @Column(name = "max_minutes_per_day", nullable = false)
    private int maxMinutesPerDay = 180;

    @Column(name = "block_minutes", nullable = false)
    private int blockMinutes = 60;

    @Column(name = "break_minutes", nullable = false)
    private int breakMinutes = 15;

    @Column(name = "horizon_days", nullable = false)
    private int horizonDays = 7;

    @Column(name = "include_weekends", nullable = false)
    private boolean includeWeekends = true;

    @Column(name = "auto_replan", nullable = false)
    private boolean autoReplan = true;

    @Column(name = "last_replan_at")
    private Instant lastReplanAt;

    @Column(name = "last_replan_reason")
    private String lastReplanReason;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
