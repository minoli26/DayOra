package com.dayora.study.rag.quiz.repository;

import com.dayora.study.rag.quiz.domain.QuizAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuizAnswerRepository extends JpaRepository<QuizAnswer, UUID> {

    List<QuizAnswer> findByAttemptIdAndUserId(UUID attemptId, UUID userId);

    Optional<QuizAnswer> findByIdAndUserId(UUID id, UUID userId);
}
