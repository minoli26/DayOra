package com.dayora.study.session.repository;

import com.dayora.study.session.domain.StudySession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudySessionRepository extends JpaRepository<StudySession, UUID> {

    Optional<StudySession> findByIdAndUserId(UUID id, UUID userId);

    List<StudySession> findByUserIdAndPlannedStartBetweenOrderByPlannedStartAsc(UUID userId, Instant from, Instant to);
}
