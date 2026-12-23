package com.dayora.study.rag.quiz.repository;

import com.dayora.study.rag.quiz.domain.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {

    Optional<QuizAttempt> findByIdAndUserId(UUID id, UUID userId);

    List<QuizAttempt> findByUserIdOrderByCompletedAtDesc(UUID userId);

    List<QuizAttempt> findByQuizIdAndUserIdOrderByCompletedAtDesc(UUID quizId, UUID userId);
}
