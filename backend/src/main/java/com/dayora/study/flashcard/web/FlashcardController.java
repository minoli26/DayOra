package com.dayora.study.flashcard.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.common.storage.StorageService;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.CardDto;
import com.dayora.study.flashcard.service.FlashcardService.CardRequest;
import com.dayora.study.flashcard.service.FlashcardService.DeckDto;
import com.dayora.study.flashcard.service.FlashcardService.DeckRequest;
import com.dayora.study.flashcard.service.FlashcardService.DueCount;
import com.dayora.study.flashcard.service.FlashcardService.ImageRequest;
import com.dayora.study.flashcard.service.FlashcardService.ImageUploadRequest;
import com.dayora.study.flashcard.service.FlashcardService.ReviewRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Flashcards")
@RestController
@RequestMapping("/api")
public class FlashcardController {

    private final FlashcardService service;

    public FlashcardController(FlashcardService service) {
        this.service = service;
    }

    @GetMapping("/decks")
    public List<DeckDto> decks(@RequestParam(required = false) UUID moduleId) {
        return service.decks(CurrentUser.id(), moduleId);
    }

    @GetMapping("/decks/{id}")
    public DeckDto deck(@PathVariable UUID id) {
        return service.deck(CurrentUser.id(), id);
    }

    @PostMapping("/decks")
    @ResponseStatus(HttpStatus.CREATED)
    public DeckDto createDeck(@Valid @RequestBody DeckRequest req) {
        return service.createDeck(CurrentUser.id(), req);
    }

    @PutMapping("/decks/{id}")
    public DeckDto updateDeck(@PathVariable UUID id, @Valid @RequestBody DeckRequest req) {
        return service.updateDeck(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/decks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDeck(@PathVariable UUID id) {
        service.deleteDeck(CurrentUser.id(), id);
    }

    @GetMapping("/decks/{id}/cards")
    public List<CardDto> cards(@PathVariable UUID id) {
        return service.cards(CurrentUser.id(), id);
    }

    @PostMapping("/decks/{id}/cards")
    @ResponseStatus(HttpStatus.CREATED)
    public CardDto addCard(@PathVariable UUID id, @Valid @RequestBody CardRequest req) {
        return service.addCard(CurrentUser.id(), id, req);
    }

    @GetMapping("/decks/{id}/review")
    public List<CardDto> due(@PathVariable UUID id) {
        return service.due(CurrentUser.id(), id);
    }

    @PutMapping("/flashcards/{id}")
    public CardDto updateCard(@PathVariable UUID id, @Valid @RequestBody CardRequest req) {
        return service.updateCard(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/flashcards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCard(@PathVariable UUID id) {
        service.deleteCard(CurrentUser.id(), id);
    }

    @PostMapping("/flashcards/{id}/review")
    public CardDto review(@PathVariable UUID id, @Valid @RequestBody ReviewRequest req) {
        return service.review(CurrentUser.id(), id, req.rating());
    }

    @PostMapping("/flashcards/{id}/image/upload-url")
    public StorageService.PresignedUpload imageUploadUrl(@PathVariable UUID id, @Valid @RequestBody ImageUploadRequest req) {
        return service.imageUploadUrl(CurrentUser.id(), id, req);
    }

    @PutMapping("/flashcards/{id}/image")
    public CardDto setImage(@PathVariable UUID id, @RequestBody ImageRequest req) {
        return service.setImage(CurrentUser.id(), id, req.key());
    }

    @GetMapping("/flashcards/due-count")
    public DueCount dueCount() {
        return service.dueCount(CurrentUser.id());
    }
}
