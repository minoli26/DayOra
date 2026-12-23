package com.dayora.study.rag.quiz.service;

import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.CardRequest;
import com.dayora.study.flashcard.service.FlashcardService.DeckDto;
import com.dayora.study.flashcard.service.FlashcardService.DeckRequest;
import com.dayora.study.rag.quiz.domain.QuizQuestion;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * E12-06 every wrong answer becomes a flashcard in the module's "Quiz mistakes" deck, so spaced repetition (SM-2,
 * E13-03) brings it back. A question already in the deck is not added twice.
 */
@Component
public class MistakeCards {

    public static final String DECK_PREFIX = "Quiz mistakes";

    public record Result(UUID deckId, int created) {
    }

    private final FlashcardService flashcards;

    public MistakeCards(FlashcardService flashcards) {
        this.flashcards = flashcards;
    }

    public Result add(UUID userId, ModuleRef module, List<QuizQuestion> wrong) {
        if (wrong.isEmpty()) {
            return new Result(find(userId, module.id()).map(DeckDto::id).orElse(null), 0);
        }
        UUID deckId = find(userId, module.id()).map(DeckDto::id).orElseGet(() -> flashcards.createDeck(userId,
                new DeckRequest(DECK_PREFIX + " \u00B7 " + module.code(), module.id(),
                        "Questions you got wrong in quizzes. Added automatically.")).id());
        Set<String> fronts = new HashSet<>();
        flashcards.cards(userId, deckId).forEach(c -> fronts.add(key(c.front())));
        int created = 0;
        for (QuizQuestion q : wrong) {
            String front = clip(q.getPrompt(), 2000);
            if (!fronts.add(key(front))) {
                continue;
            }
            flashcards.addCard(userId, deckId, new CardRequest(front, clip(back(q), 4000)));
            created++;
        }
        return new Result(deckId, created);
    }

    static String back(QuizQuestion q) {
        StringBuilder b = new StringBuilder(q.getAnswer());
        if (q.getExplanation() != null && !q.getExplanation().isBlank()
                && !q.getExplanation().strip().equalsIgnoreCase(q.getAnswer().strip())) {
            b.append("\n\n").append(q.getExplanation().strip());
        }
        if (q.getSourceTitle() != null) {
            b.append("\n\nSource: ").append(q.getSourceTitle());
            if (q.getPage() != null) {
                b.append(", page ").append(q.getPage());
            }
        }
        return b.toString();
    }

    private Optional<DeckDto> find(UUID userId, UUID moduleId) {
        return flashcards.decks(userId, moduleId).stream().filter(d -> d.name().startsWith(DECK_PREFIX)).findFirst();
    }

    private static String key(String s) {
        return s.strip().toLowerCase(Locale.ROOT);
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
