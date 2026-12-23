package com.dayora.study.rag.quiz.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One completed run of a quiz: the quiz history (E12-05). */
@Getter
@Setter
@Entity
@Table(name = "quiz_attempts")
public class QuizAttempt extends UserOwnedEntity {

    @Column(name = "quiz_id", nullable = false)
    private UUID quizId;

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private int correct;

    @Column(nullable = false)
    private int total;

    @Column(nullable = false)
    private BigDecimal score;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;
}
