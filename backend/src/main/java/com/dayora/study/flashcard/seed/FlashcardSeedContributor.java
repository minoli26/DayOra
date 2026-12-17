package com.dayora.study.flashcard.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.flashcard.domain.FlashcardReview;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.CardRequest;
import com.dayora.study.flashcard.service.FlashcardService.DeckRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** A demo deck with a few reviewed and a few new cards (E00-11 + E13). */
@Component
public class FlashcardSeedContributor implements SeedContributor {

    private final AcademicService academic;
    private final FlashcardService flashcards;

    public FlashcardSeedContributor(AcademicService academic, FlashcardService flashcards) {
        this.academic = academic;
        this.flashcards = flashcards;
    }

    @Override
    public int order() {
        return 45;
    }

    @Override
    public String name() {
        return "flashcards";
    }

    @Override
    public void seed(SeedContext ctx) {
        List<ModuleDto> modules = academic.listModules(ctx.userId(), null);
        UUID moduleId = modules.isEmpty() ? null : modules.get(0).id();
        UUID deck = flashcards.createDeck(ctx.userId(), new DeckRequest("Design patterns", moduleId,
                "Gang of Four patterns for the final exam")).id();
        List<String[]> qa = List.of(
                new String[]{"Singleton", "Ensures a class has only one instance and gives a global access point."},
                new String[]{"Observer", "Objects subscribe to another object and are notified when it changes."},
                new String[]{"Strategy", "A family of interchangeable algorithms chosen at run time."},
                new String[]{"Adapter", "Converts one interface into another that clients expect."},
                new String[]{"Factory Method", "Subclasses decide which class to instantiate."},
                new String[]{"Decorator", "Adds behaviour to an object dynamically by wrapping it."});
        int i = 0;
        for (String[] card : qa) {
            UUID id = flashcards.addCard(ctx.userId(), deck, new CardRequest("What does the " + card[0]
                    + " pattern do?", card[1])).id();
            if (i++ < 3) {
                flashcards.review(ctx.userId(), id, FlashcardReview.Rating.GOOD);
            }
        }
    }
}
