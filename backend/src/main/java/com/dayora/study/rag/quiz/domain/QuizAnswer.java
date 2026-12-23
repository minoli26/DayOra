package com.dayora.study.rag.quiz.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** The answer to one question in an attempt and how it was marked (E12-05). */
@Getter
@Setter
@Entity
@Table(name = "quiz_answers")
public class QuizAnswer extends UserOwnedEntity {

    @Column(name = "attempt_id", nullable = false)
    private UUID attemptId;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    private String given;

    @Column(name = "choice_index")
    private Integer choiceIndex;

    @Column(nullable = false)
    private boolean correct;

    @Enumerated(EnumType.STRING)
    @Column(name = "marked_by", nullable = false)
    private MarkedBy markedBy;

    private String feedback;

    /** AUTO: multiple choice; SELF: the student marked it; AI: the language model; KEYWORDS: key-word overlap. */
    public enum MarkedBy { AUTO, SELF, AI, KEYWORDS }
}
