package com.dayora.study.flashcard.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.flashcard.ai.CardSuggester;
import com.dayora.study.flashcard.ai.CardSuggester.SaveRequest;
import com.dayora.study.flashcard.ai.CardSuggester.Saved;
import com.dayora.study.flashcard.ai.CardSuggester.SuggestRequest;
import com.dayora.study.flashcard.ai.CardSuggester.Suggestions;
import com.dayora.study.flashcard.schedule.ReviewPlanner;
import com.dayora.study.flashcard.schedule.ReviewPlanner.Planned;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.DueDeck;
import com.dayora.study.session.service.StudyService.SessionDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Flashcards")
@RestController
@RequestMapping("/api")
public class FlashcardAssistController {

    private final CardSuggester suggester;
    private final ReviewPlanner planner;
    private final FlashcardService flashcards;

    public FlashcardAssistController(CardSuggester suggester, ReviewPlanner planner, FlashcardService flashcards) {
        this.suggester = suggester;
        this.planner = planner;
        this.flashcards = flashcards;
    }

    public record DayCount(LocalDate date, int due) {
    }

    public record ReviewOverview(int due, List<DueDeck> decks, List<DayCount> nextDays, SessionDto planned) {
    }

    @Operation(summary = "Flashcard suggestions from lecture materials, not saved yet (E13-02)")
    @PostMapping("/decks/{id}/suggestions")
    public Suggestions suggest(@PathVariable UUID id, @Valid @RequestBody SuggestRequest req) {
        return suggester.suggest(CurrentUser.id(), id, req);
    }

    @Operation(summary = "Save reviewed and edited suggestions (E13-02)")
    @PostMapping("/decks/{id}/cards/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public Saved save(@PathVariable UUID id, @Valid @RequestBody SaveRequest req) {
        return suggester.save(CurrentUser.id(), id, req);
    }

    @Operation(summary = "Due cards, next 7 days and the planned review session (E13-04)")
    @GetMapping("/flashcards/reviews")
    public ReviewOverview reviews() {
        UUID user = CurrentUser.id();
        List<DueDeck> decks = flashcards.dueDecks(user);
        List<DayCount> days = flashcards.dueForecast(user, 7).entrySet().stream()
                .map(e -> new DayCount(e.getKey(), e.getValue())).toList();
        return new ReviewOverview(decks.stream().mapToInt(DueDeck::due).sum(), decks, days,
                planner.upcoming(user).orElse(null));
    }

    @Operation(summary = "Plan a review session in the next free slot (E13-04)")
    @PostMapping("/flashcards/review-session")
    public Planned plan() {
        return planner.plan(CurrentUser.id());
    }
}
