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

/** Time actually studied - from the Pomodoro timer or entered by hand (E11-02, E11-03). */
@Getter
@Setter
@Entity
@Table(name = "study_logs")
public class StudyLog extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "assignment_id")
    private UUID assignmentId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source = Source.MANUAL;

    @Column(nullable = false)
    private int pomodoros;

    @Column(name = "focus_rating")
    private Short focusRating;

    private String notes;

    public enum Source { TIMER, MANUAL }
}
