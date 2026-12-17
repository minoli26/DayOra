package com.dayora.study.assessment.repository;

import com.dayora.study.assessment.domain.AssignmentStatusChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentStatusChangeRepository extends JpaRepository<AssignmentStatusChange, UUID> {

    Optional<AssignmentStatusChange> findByIdAndUserId(UUID id, UUID userId);

    List<AssignmentStatusChange> findByAssignmentIdOrderByChangedAtAsc(UUID assignmentId);
}
