package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** A personal to-do with an optional due date, time and reminder (E17-01). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "personal_tasks")
public class PersonalTask extends UserOwnedEntity {

    public enum Category { HOME, HEALTH, ERRANDS, SOCIAL, FAMILY, OTHER }

    @Column(nullable = false)
    private String title;

    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category = Category.OTHER;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "due_time")
    private LocalTime dueTime;

    @Column(name = "reminder_minutes")
    private Integer reminderMinutes;

    @Column(name = "reminded_at")
    private Instant remindedAt;

    /** Optional, counted as personal time in the workload view (E16-05). */
    @Column(name = "estimate_minutes")
    private Integer estimateMinutes;

    @Column(nullable = false)
    private boolean done;

    @Column(name = "completed_at")
    private Instant completedAt;
}
