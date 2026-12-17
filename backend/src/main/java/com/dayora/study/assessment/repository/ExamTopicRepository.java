package com.dayora.study.assessment.repository;

import com.dayora.study.assessment.domain.ExamTopic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExamTopicRepository extends JpaRepository<ExamTopic, UUID> {

    Optional<ExamTopic> findByIdAndUserId(UUID id, UUID userId);

    List<ExamTopic> findByExamIdOrderBySortOrderAscCreatedAtAsc(UUID examId);

    List<ExamTopic> findByExamIdIn(Collection<UUID> examIds);
}
