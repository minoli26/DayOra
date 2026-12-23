package com.dayora.study.flashcard.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.storage.StorageService;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.flashcard.domain.Deck;
import com.dayora.study.flashcard.domain.Flashcard;
import com.dayora.study.flashcard.domain.FlashcardReview;
import com.dayora.study.flashcard.repository.DeckRepository;
import com.dayora.study.flashcard.repository.FlashcardRepository;
import com.dayora.study.flashcard.repository.FlashcardReviewRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Decks and cards (E13-01) and SM-2 reviews (E13-03). */
@Service
public class FlashcardService {

    private final DeckRepository decks;
    private final FlashcardRepository cards;
    private final FlashcardReviewRepository reviews;
    private final AcademicService academic;
    private final StorageService storage;
    private final AppClock clock;

    public FlashcardService(DeckRepository decks, FlashcardRepository cards, FlashcardReviewRepository reviews,
                            AcademicService academic, StorageService storage, AppClock clock) {
        this.decks = decks;
        this.cards = cards;
        this.reviews = reviews;
        this.academic = academic;
        this.storage = storage;
        this.clock = clock;
    }

    public record DeckRequest(@NotBlank @Size(max = 120) String name, UUID moduleId, @Size(max = 2000) String description) {
    }

    public record CardRequest(@NotBlank @Size(max = 2000) String front, @NotBlank @Size(max = 4000) String back) {
    }

    public record ReviewRequest(@NotNull FlashcardReview.Rating rating) {
    }

    public record ImageUploadRequest(@NotBlank String fileName, @NotBlank String contentType, @Positive long size) {
    }

    public record ImageRequest(String key) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record DeckDto(UUID id, ModuleTag module, String name, String description, int totalCards, int dueCards,
                          int newCards) {
    }

    public record CardDto(UUID id, UUID deckId, String front, String back, String imageUrl, BigDecimal easeFactor,
                          int intervalDays, int repetitions, LocalDate dueDate, Instant lastReviewedAt) {
    }

    public record DueCount(long due) {
    }

    // ---------- decks ----------

    @Transactional(readOnly = true)
    public List<DeckDto> decks(UUID userId, UUID moduleId) {
        List<Deck> list = moduleId == null ? decks.findByUserIdOrderByNameAsc(userId)
                : decks.findByUserIdAndModuleIdOrderByNameAsc(userId, moduleId);
        Map<UUID, List<Flashcard>> byDeck = cards.findByDeckIdIn(list.stream().map(Deck::getId).toList()).stream()
                .collect(Collectors.groupingBy(Flashcard::getDeckId));
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        return list.stream().map(d -> toDto(d, mods.get(d.getModuleId()), byDeck.getOrDefault(d.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DeckDto deck(UUID userId, UUID id) {
        Deck d = deck0(userId, id);
        return toDto(d, d.getModuleId() == null ? null : academic.moduleRefs(userId).get(d.getModuleId()),
                cards.findByDeckIdOrderByCreatedAtAsc(id));
    }

    @Transactional
    public DeckDto createDeck(UUID userId, DeckRequest req) {
        Deck d = new Deck();
        d.setUserId(userId);
        apply(userId, d, req);
        decks.save(d);
        return deck(userId, d.getId());
    }

    @Transactional
    public DeckDto updateDeck(UUID userId, UUID id, DeckRequest req) {
        Deck d = deck0(userId, id);
        apply(userId, d, req);
        return deck(userId, id);
    }

    @Transactional
    public void deleteDeck(UUID userId, UUID id) {
        Deck d = deck0(userId, id);
        cards.findByDeckIdOrderByCreatedAtAsc(id).stream().filter(c -> c.getImageKey() != null)
                .forEach(c -> storage.delete(userId, c.getImageKey()));
        decks.delete(d);
    }

    // ---------- cards ----------

    @Transactional(readOnly = true)
    public List<CardDto> cards(UUID userId, UUID deckId) {
        deck0(userId, deckId);
        return cards.findByDeckIdOrderByCreatedAtAsc(deckId).stream().map(this::toDto).toList();
    }

    @Transactional
    public CardDto addCard(UUID userId, UUID deckId, CardRequest req) {
        deck0(userId, deckId);
        Flashcard c = new Flashcard();
        c.setUserId(userId);
        c.setDeckId(deckId);
        c.setFront(req.front().trim());
        c.setBack(req.back().trim());
        c.setDueDate(clock.today());
        cards.save(c);
        return toDto(c);
    }

    @Transactional
    public CardDto updateCard(UUID userId, UUID id, CardRequest req) {
        Flashcard c = card(userId, id);
        c.setFront(req.front().trim());
        c.setBack(req.back().trim());
        return toDto(c);
    }

    @Transactional
    public void deleteCard(UUID userId, UUID id) {
        Flashcard c = card(userId, id);
        if (c.getImageKey() != null) {
            storage.delete(userId, c.getImageKey());
        }
        cards.delete(c);
    }

    @Transactional(readOnly = true)
    public StorageService.PresignedUpload imageUploadUrl(UUID userId, UUID id, ImageUploadRequest req) {
        card(userId, id);
        if (!req.contentType().startsWith("image/")) {
            throw new BadRequestException("FILE_TYPE_NOT_ALLOWED", "Card pictures must be images");
        }
        return storage.presignUpload(userId, "flashcards", req.fileName(), req.contentType(), req.size());
    }

    /** Attach (key) or remove (null key) the card picture. */
    @Transactional
    public CardDto setImage(UUID userId, UUID id, String key) {
        Flashcard c = card(userId, id);
        if (key != null) {
            storage.requireOwned(userId, key);
        }
        if (c.getImageKey() != null && !c.getImageKey().equals(key)) {
            storage.delete(userId, c.getImageKey());
        }
        c.setImageKey(key);
        return toDto(c);
    }

    // ---------- reviews (E13-03) ----------

    /** Cards due today or earlier, oldest first (at most 100 per session). */
    @Transactional(readOnly = true)
    public List<CardDto> due(UUID userId, UUID deckId) {
        deck0(userId, deckId);
        return cards.findTop100ByDeckIdAndDueDateLessThanEqualOrderByDueDateAscCreatedAtAsc(deckId, clock.today())
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public CardDto review(UUID userId, UUID id, FlashcardReview.Rating rating) {
        Flashcard c = card(userId, id);
        Sm2.State next = Sm2.next(new Sm2.State(c.getEaseFactor(), c.getIntervalDays(), c.getRepetitions()),
                rating.quality());
        c.setEaseFactor(next.easeFactor());
        c.setIntervalDays(next.intervalDays());
        c.setRepetitions(next.repetitions());
        c.setDueDate(clock.today().plusDays(next.intervalDays()));
        c.setLastReviewedAt(clock.now());
        FlashcardReview r = new FlashcardReview();
        r.setUserId(userId);
        r.setCardId(c.getId());
        r.setRating(rating);
        r.setIntervalDays(next.intervalDays());
        r.setEaseFactor(next.easeFactor());
        r.setReviewedAt(clock.now());
        reviews.save(r);
        return toDto(c);
    }

    /** E13-04 decks with cards due today or earlier, most due first. */
    public record DueDeck(UUID deckId, String name, UUID moduleId, int due) {
    }

    @Transactional(readOnly = true)
    public List<DueDeck> dueDecks(UUID userId) {
        LocalDate today = clock.today();
        List<Deck> all = decks.findByUserIdOrderByNameAsc(userId);
        Map<UUID, List<Flashcard>> byDeck = cards.findByDeckIdIn(all.stream().map(Deck::getId).toList()).stream()
                .collect(java.util.stream.Collectors.groupingBy(Flashcard::getDeckId));
        return all.stream().map(d -> new DueDeck(d.getId(), d.getName(), d.getModuleId(),
                        (int) byDeck.getOrDefault(d.getId(), List.of()).stream()
                                .filter(c -> !c.getDueDate().isAfter(today)).count()))
                .filter(d -> d.due() > 0)
                .sorted(java.util.Comparator.comparingInt(DueDeck::due).reversed()).toList();
    }

    /** E13-04 cards falling due on each of the next days (today includes overdue cards). */
    @Transactional(readOnly = true)
    public Map<LocalDate, Integer> dueForecast(UUID userId, int days) {
        LocalDate today = clock.today();
        Map<LocalDate, Integer> out = new java.util.LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            out.put(today.plusDays(i), 0);
        }
        List<UUID> deckIds = decks.findByUserIdOrderByNameAsc(userId).stream().map(Deck::getId).toList();
        for (Flashcard c : cards.findByDeckIdIn(deckIds)) {
            LocalDate day = c.getDueDate().isBefore(today) ? today : c.getDueDate();
            out.computeIfPresent(day, (k, v) -> v + 1);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public DueCount dueCount(UUID userId) {
        return new DueCount(cards.countByUserIdAndDueDateLessThanEqual(userId, clock.today()));
    }

    // ---------- helpers ----------

    private void apply(UUID userId, Deck d, DeckRequest req) {
        if (req.moduleId() != null) {
            academic.requireModule(userId, req.moduleId());
        }
        d.setModuleId(req.moduleId());
        d.setName(req.name().trim());
        d.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
    }

    private Deck deck0(UUID userId, UUID id) {
        return decks.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Deck"));
    }

    private Flashcard card(UUID userId, UUID id) {
        return cards.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Flashcard"));
    }

    private DeckDto toDto(Deck d, ModuleRef m, List<Flashcard> list) {
        LocalDate today = clock.today();
        int due = (int) list.stream().filter(c -> !c.getDueDate().isAfter(today)).count();
        int fresh = (int) list.stream().filter(c -> c.getLastReviewedAt() == null).count();
        return new DeckDto(d.getId(), m == null ? null : new ModuleTag(m.id(), m.code(), m.name(), m.color()),
                d.getName(), d.getDescription(), list.size(), due, fresh);
    }

    private CardDto toDto(Flashcard c) {
        String url = c.getImageKey() == null ? null : storage.presignDownload(c.getUserId(), c.getImageKey());
        return new CardDto(c.getId(), c.getDeckId(), c.getFront(), c.getBack(), url, c.getEaseFactor(),
                c.getIntervalDays(), c.getRepetitions(), c.getDueDate(), c.getLastReviewedAt());
    }
}
