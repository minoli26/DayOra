package com.dayora.study.flashcard.repository;

import com.dayora.study.flashcard.domain.FlashcardReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FlashcardReviewRepository extends JpaRepository<FlashcardReview, UUID> {

    List<FlashcardReview> findByCardIdOrderByReviewedAtAsc(UUID cardId);
}
