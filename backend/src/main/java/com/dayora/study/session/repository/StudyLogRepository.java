package com.dayora.study.session.repository;

import com.dayora.study.session.domain.StudyLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudyLogRepository extends JpaRepository<StudyLog, UUID> {

    Optional<StudyLog> findByIdAndUserId(UUID id, UUID userId);

    List<StudyLog> findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(UUID userId, Instant from, Instant to);

    List<StudyLog> findByUserIdAndModuleIdOrderByStartedAtDesc(UUID userId, UUID moduleId);
}
