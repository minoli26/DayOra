package com.dayora.study.assessment.repository;

import com.dayora.study.assessment.domain.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {

    Optional<Assignment> findByIdAndUserId(UUID id, UUID userId);

    List<Assignment> findByUserIdOrderByDueAtAsc(UUID userId);

    List<Assignment> findByUserIdAndModuleIdOrderByDueAtAsc(UUID userId, UUID moduleId);

    List<Assignment> findByUserIdAndDueAtBetweenOrderByDueAtAsc(UUID userId, Instant from, Instant to);
}
