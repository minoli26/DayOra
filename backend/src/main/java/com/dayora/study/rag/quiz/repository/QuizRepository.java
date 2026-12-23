package com.dayora.study.rag.quiz.repository;

import com.dayora.study.rag.quiz.domain.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuizRepository extends JpaRepository<Quiz, UUID> {

    Optional<Quiz> findByIdAndUserId(UUID id, UUID userId);

    List<Quiz> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<Quiz> findByUserIdAndModuleIdOrderByCreatedAtDesc(UUID userId, UUID moduleId);
}
