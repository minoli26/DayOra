package com.dayora.study.assessment.repository;

import com.dayora.study.assessment.domain.AssignmentSubtask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentSubtaskRepository extends JpaRepository<AssignmentSubtask, UUID> {

    Optional<AssignmentSubtask> findByIdAndUserId(UUID id, UUID userId);

    List<AssignmentSubtask> findByAssignmentIdOrderBySortOrderAscCreatedAtAsc(UUID assignmentId);

    List<AssignmentSubtask> findByAssignmentIdIn(Collection<UUID> assignmentIds);
}
