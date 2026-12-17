package com.dayora.study.flashcard.repository;

import com.dayora.study.flashcard.domain.Flashcard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FlashcardRepository extends JpaRepository<Flashcard, UUID> {

    Optional<Flashcard> findByIdAndUserId(UUID id, UUID userId);

    List<Flashcard> findByDeckIdOrderByCreatedAtAsc(UUID deckId);

    List<Flashcard> findByDeckIdIn(Collection<UUID> deckIds);

    List<Flashcard> findTop100ByDeckIdAndDueDateLessThanEqualOrderByDueDateAscCreatedAtAsc(UUID deckId, LocalDate day);

    long countByUserIdAndDueDateLessThanEqual(UUID userId, LocalDate day);
}
