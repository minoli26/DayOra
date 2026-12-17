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

/** One status change of an assignment (E10-02). */
@Getter
@Setter
@Entity
@Table(name = "assignment_status_log")
public class AssignmentStatusChange extends UserOwnedEntity {

    @Column(name = "assignment_id", nullable = false)
    private UUID assignmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private Assignment.Status fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private Assignment.Status toStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;
}
