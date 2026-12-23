package com.dayora.study.rag.quiz.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

/** One question; it keeps the chunk and page it came from (E12-04). */
@Getter
@Setter
@Entity
@Table(name = "quiz_questions")
public class QuizQuestion extends UserOwnedEntity {

    @Column(name = "quiz_id", nullable = false)
    private UUID quizId;

    @Column(nullable = false)
    private int seq;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Kind kind;

    @Column(nullable = false)
    private String prompt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> options;

    @Column(name = "correct_index")
    private Integer correctIndex;

    @Column(nullable = false)
    private String answer;

    private String explanation;

    @Column(nullable = false)
    private String topic;

    @Column(name = "chunk_id")
    private UUID chunkId;

    @Column(name = "material_id")
    private UUID materialId;

    @Column(name = "source_title")
    private String sourceTitle;

    private Integer page;

    public enum Kind { MCQ, SHORT }
}
