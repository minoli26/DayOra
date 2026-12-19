package com.dayora.study.assessment.domain;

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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A coursework item with due date, weighting, effort and difficulty (E10-01, E10-02). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "assignments")
public class Assignment extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(nullable = false)
    private BigDecimal weight = BigDecimal.ZERO;

    @Column(name = "effort_hours")
    private BigDecimal effortHours;

    @Column(nullable = false)
    private short difficulty = 3;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.NOT_STARTED;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    private BigDecimal marks;

    @Column(name = "max_marks", nullable = false)
    private BigDecimal maxMarks = BigDecimal.valueOf(100);

    private String feedback;

    @Column(name = "graded_at")
    private Instant gradedAt;

    public enum Status { NOT_STARTED, IN_PROGRESS, SUBMITTED, GRADED }
}
