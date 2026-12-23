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

/** A quiz generated from lecture materials (E12-04). */
@Getter
@Setter
@Entity
@Table(name = "quizzes")
public class Quiz extends UserOwnedEntity {

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false)
    private String title;

    private String topic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "generated_by", nullable = false)
    private GeneratedBy generatedBy;

    @Column(name = "question_count", nullable = false)
    private int questionCount;

    public enum Difficulty { EASY, MEDIUM, HARD }

    /** AI: every question from the language model; LOCAL: built from the notes without AI; MIXED: both. */
    public enum GeneratedBy { AI, LOCAL, MIXED }
}
