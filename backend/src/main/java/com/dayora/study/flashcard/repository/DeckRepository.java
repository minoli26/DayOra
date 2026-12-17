package com.dayora.study.flashcard.repository;

import com.dayora.study.flashcard.domain.Deck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeckRepository extends JpaRepository<Deck, UUID> {

    Optional<Deck> findByIdAndUserId(UUID id, UUID userId);

    List<Deck> findByUserIdOrderByNameAsc(UUID userId);

    List<Deck> findByUserIdAndModuleIdOrderByNameAsc(UUID userId, UUID moduleId);
}
