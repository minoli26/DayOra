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

/** A mid-term, final, quiz or practical exam (E10-03). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "exams")
public class Exam extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "exam_type", nullable = false)
    private Type examType = Type.FINAL;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes = 120;

    private String venue;

    @Column(nullable = false)
    private BigDecimal weight = BigDecimal.ZERO;

    private BigDecimal marks;

    @Column(name = "max_marks", nullable = false)
    private BigDecimal maxMarks = BigDecimal.valueOf(100);

    private String notes;

    public enum Type { MIDTERM, FINAL, QUIZ, PRACTICAL, VIVA }
}
