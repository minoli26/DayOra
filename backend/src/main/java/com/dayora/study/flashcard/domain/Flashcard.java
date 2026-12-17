package com.dayora.study.flashcard.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A question / answer card with its SM-2 schedule (E13-01, E13-03). */
@Getter
@Setter
@Entity
@Table(name = "flashcards")
public class Flashcard extends UserOwnedEntity {

    @Column(name = "deck_id", nullable = false)
    private UUID deckId;

    @Column(nullable = false)
    private String front;

    @Column(nullable = false)
    private String back;

    @Column(name = "image_key")
    private String imageKey;

    @Column(name = "ease_factor", nullable = false)
    private BigDecimal easeFactor = new BigDecimal("2.50");

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Column(nullable = false)
    private int repetitions;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "last_reviewed_at")
    private Instant lastReviewedAt;
}
