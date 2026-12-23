package com.dayora.study.flashcard.schedule;

import com.dayora.common.spi.TodaySmartSource;
import com.dayora.common.time.AppClock;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.DueDeck;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** E13-04 "X cards due" on the Today page, with the planned review time when there is one. */
@Component
class FlashcardsDueCard implements TodaySmartSource {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ENGLISH);

    private final FlashcardService flashcards;
    private final ReviewPlanner planner;
    private final AppClock clock;

    FlashcardsDueCard(FlashcardService flashcards, ReviewPlanner planner, AppClock clock) {
        this.flashcards = flashcards;
        this.planner = planner;
        this.clock = clock;
    }

    @Override
    public int order() {
        return 40;
    }

    @Override
    public List<SmartCard> cards(UUID userId) {
        List<DueDeck> due = flashcards.dueDecks(userId);
        int cards = due.stream().mapToInt(DueDeck::due).sum();
        if (cards == 0) {
            return List.of();
        }
        String decks = String.join(", ", due.stream().limit(3).map(DueDeck::name).toList());
        String plan = planner.upcoming(userId)
                .map(s -> " Review planned " + TIME.format(s.plannedStart().atZone(clock.zone())) + ".")
                .orElse(" About " + ReviewPlanner.minutesFor(cards) + " minutes.");
        return List.of(new SmartCard("flashcards-due", "Flashcards due", cards + (cards == 1 ? " card" : " cards"),
                "Spaced repetition says you are about to forget these (" + decks + ")." + plan,
                cards >= 40 ? Tone.WARNING : Tone.NEUTRAL, "/flashcards"));
    }
}
