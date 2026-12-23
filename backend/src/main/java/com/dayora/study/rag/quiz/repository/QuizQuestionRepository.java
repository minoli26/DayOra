package com.dayora.study.rag.quiz.repository;

import com.dayora.study.rag.quiz.domain.QuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, UUID> {

    List<QuizQuestion> findByQuizIdAndUserIdOrderBySeq(UUID quizId, UUID userId);

    List<QuizQuestion> findByIdInAndUserId(Collection<UUID> ids, UUID userId);
}
