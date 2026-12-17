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

/** A checklist step of an assignment (E10-05). */
@Getter
@Setter
@Entity
@Table(name = "assignment_subtasks")
public class AssignmentSubtask extends UserOwnedEntity {

    @Column(name = "assignment_id", nullable = false)
    private UUID assignmentId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private boolean done;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
