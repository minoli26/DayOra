package com.dayora.study.flashcard.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One review of a card - kept for history and future statistics (E13-03). */
@Getter
@Setter
@Entity
@Table(name = "flashcard_reviews")
public class FlashcardReview extends UserOwnedEntity {

    @Column(name = "card_id", nullable = false)
    private UUID cardId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rating rating;

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Column(name = "ease_factor", nullable = false)
    private BigDecimal easeFactor;

    @Column(name = "reviewed_at", nullable = false)
    private Instant reviewedAt;

    /** Buttons shown after the answer, mapped to SM-2 quality 0, 3, 4 and 5. */
    public enum Rating {
        AGAIN(0), HARD(3), GOOD(4), EASY(5);

        private final int quality;

        Rating(int quality) {
            this.quality = quality;
        }

        public int quality() {
            return quality;
        }
    }
}
