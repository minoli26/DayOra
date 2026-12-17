package com.dayora.study.session.domain;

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

/** A planned block of study for a module or assignment (E11-01). */
@Getter
@Setter
@Entity
@Table(name = "study_sessions")
public class StudySession extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(name = "assignment_id")
    private UUID assignmentId;

    @Column(nullable = false)
    private String title;

    @Column(name = "planned_start", nullable = false)
    private Instant plannedStart;

    @Column(name = "planned_minutes", nullable = false)
    private int plannedMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PLANNED;

    private String notes;

    public enum Status { PLANNED, DONE, SKIPPED }
}
