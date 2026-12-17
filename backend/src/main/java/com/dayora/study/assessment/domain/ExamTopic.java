package com.dayora.study.assessment.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A topic to revise for an exam (E10-03). */
@Getter
@Setter
@Entity
@Table(name = "exam_topics")
public class ExamTopic extends UserOwnedEntity {

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private boolean covered;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
