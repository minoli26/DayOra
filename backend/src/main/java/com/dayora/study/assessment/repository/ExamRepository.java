package com.dayora.study.assessment.repository;

import com.dayora.study.assessment.domain.Exam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExamRepository extends JpaRepository<Exam, UUID> {

    Optional<Exam> findByIdAndUserId(UUID id, UUID userId);

    List<Exam> findByUserIdOrderByStartsAtAsc(UUID userId);

    List<Exam> findByUserIdAndModuleIdOrderByStartsAtAsc(UUID userId, UUID moduleId);
}
