package com.dayora.study.flashcard.ai;

import com.dayora.ai.llm.LlmGateway;
import com.dayora.ai.llm.LlmJson;
import com.dayora.ai.llm.LlmRequest;
import com.dayora.common.exception.BadRequestException;
import com.dayora.study.flashcard.service.FlashcardService;
import com.dayora.study.flashcard.service.FlashcardService.CardDto;
import com.dayora.study.flashcard.service.FlashcardService.CardRequest;
import com.dayora.study.flashcard.service.FlashcardService.DeckDto;
import com.dayora.study.rag.extract.Definitions;
import com.dayora.study.rag.extract.Definitions.Definition;
import com.dayora.study.rag.index.ChunkStore;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.index.Retriever;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * E13-02 flashcards generated from lecture materials via RAG. Suggestions are returned, not saved: the student
 * reviews and edits them and saves the ones they want. With an LLM key Claude writes the cards from the selected
 * chunks (each must name its source); without one, definition sentences of the notes become cards.
 */
@Service
public class CardSuggester {

    static final int MAX_SOURCES = 10;

    private static final String SYSTEM = """
            You write flashcards for a university student from their own lecture notes. Use ONLY the sources given.
            Each card tests one fact or concept: the front is a short question or term (max 200 characters), the back
            a precise answer in one or two sentences (max 500 characters) taken from the source.
            Reply with one JSON object only: {"cards":[{"front":"...","back":"...","source":"S1"}]}
            "source" is the label of the source the card comes from. Do not repeat cards.
            """;

    public record SuggestRequest(@Size(max = 20) List<UUID> materialIds, @Size(max = 200) String topic,
                                 @Min(1) @Max(30) Integer count) {
    }

    public record SourceRef(UUID materialId, String title, int page) {
    }

    public record Suggestion(String front, String back, SourceRef source, boolean duplicate) {
    }

    public record Suggestions(boolean ai, List<Suggestion> cards) {
    }

    public record SaveRequest(@NotEmpty @Size(max = 50) List<@Valid CardRequest> cards) {
    }

    public record Saved(int created, int skipped, List<CardDto> cards) {
    }

    private final FlashcardService flashcards;
    private final ChunkStore chunks;
    private final Retriever retriever;
    private final LlmGateway llm;

    public CardSuggester(FlashcardService flashcards, ChunkStore chunks, Retriever retriever, LlmGateway llm) {
        this.flashcards = flashcards;
        this.chunks = chunks;
        this.retriever = retriever;
        this.llm = llm;
    }

    @Transactional(readOnly = true)
    public Suggestions suggest(UUID userId, UUID deckId, SuggestRequest req) {
        DeckDto deck = flashcards.deck(userId, deckId);
        UUID moduleId = deck.module() == null ? null : deck.module().id();
        List<UUID> materialIds = req.materialIds() == null ? List.of() : req.materialIds();
        if (moduleId == null && materialIds.isEmpty()) {
            throw new BadRequestException("CHOOSE_MATERIALS", "Choose lecture files, or link this deck to a module.");
        }
        int count = req.count() == null ? 10 : req.count();
        String topic = req.topic() == null || req.topic().isBlank() ? null : req.topic().strip();
        List<StoredChunk> source = topic != null
                ? retriever.search(userId, topic, moduleId, materialIds, MAX_SOURCES).stream()
                .map(h -> new StoredChunk(h.chunkId(), h.materialId(), h.materialTitle(), h.moduleId(), h.seq(),
                        h.pageFrom(), h.pageTo(), h.content())).toList()
                : chunks.chunks(userId, moduleId, materialIds);
        if (source.isEmpty()) {
            throw new BadRequestException("NO_INDEXED_MATERIALS", topic != null
                    ? "Nothing in your notes matches \"" + topic + "\"."
                    : "No indexed lecture notes for this deck yet. Upload files under Materials first.");
        }
        Set<String> existing = new HashSet<>();
        flashcards.cards(userId, deckId).forEach(c -> existing.add(key(c.front())));

        List<Suggestion> out = new ArrayList<>();
        boolean ai = false;
        if (llm.enabled()) {
            out.addAll(fromAi(userId, source.size() > MAX_SOURCES ? source.subList(0, MAX_SOURCES) : source, count,
                    topic, existing));
            ai = !out.isEmpty();
        }
        if (out.size() < count) {
            Set<String> seen = new HashSet<>();
            out.forEach(s -> seen.add(key(s.front())));
            for (Suggestion s : fromDefinitions(source, existing)) {
                if (out.size() >= count) {
                    break;
                }
                if (seen.add(key(s.front()))) {
                    out.add(s);
                }
            }
        }
        // new cards first, cards already in the deck last
        out.sort((a, b) -> Boolean.compare(a.duplicate(), b.duplicate()));
        return new Suggestions(ai, out);
    }

    /** Saves the cards the student kept (after editing); fronts already in the deck are skipped. */
    @Transactional
    public Saved save(UUID userId, UUID deckId, SaveRequest req) {
        Set<String> existing = new HashSet<>();
        flashcards.cards(userId, deckId).forEach(c -> existing.add(key(c.front())));
        List<CardDto> created = new ArrayList<>();
        int skipped = 0;
        for (CardRequest c : req.cards()) {
            if (!existing.add(key(c.front()))) {
                skipped++;
                continue;
            }
            created.add(flashcards.addCard(userId, deckId, new CardRequest(c.front().strip(), c.back().strip())));
        }
        return new Saved(created.size(), skipped, created);
    }

    private List<Suggestion> fromAi(UUID userId, List<StoredChunk> source, int count, String topic,
                                    Set<String> existing) {
        Map<String, StoredChunk> labels = new HashMap<>();
        StringBuilder user = new StringBuilder("Write ").append(count).append(" flashcards.");
        if (topic != null) {
            user.append(" Focus on: ").append(topic).append('.');
        }
        user.append("\n\nSources:\n");
        for (int i = 0; i < source.size(); i++) {
            StoredChunk c = source.get(i);
            labels.put("S" + (i + 1), c);
            user.append("\n[S").append(i + 1).append("] ").append(c.materialTitle()).append(", page ")
                    .append(c.pageFrom()).append('\n').append(c.content()).append('\n');
        }
        return llm.complete(userId, LlmRequest.small("flashcards", SYSTEM, user.toString(), 200 + count * 160))
                .flatMap(LlmJson::object).map(json -> parse(json, labels, existing)).orElse(List.of());
    }

    static List<Suggestion> parse(JsonNode json, Map<String, StoredChunk> labels, Set<String> existing) {
        List<Suggestion> out = new ArrayList<>();
        JsonNode cards = json.get("cards");
        if (cards == null || !cards.isArray()) {
            return out;
        }
        for (JsonNode c : cards) {
            String front = LlmJson.text(c, "front", 400);
            String back = LlmJson.text(c, "back", 800);
            String label = LlmJson.text(c, "source", 5);
            StoredChunk src = label == null ? null : labels.get(label);
            // a card without a known source is not grounded in the notes: drop it
            if (front == null || back == null || src == null || front.length() < 3 || front.length() > 300
                    || back.length() > 600) {
                continue;
            }
            out.add(new Suggestion(front, back, new SourceRef(src.materialId(), src.materialTitle(), src.pageFrom()),
                    existing.contains(key(front))));
        }
        return out;
    }

    static List<Suggestion> fromDefinitions(List<StoredChunk> source, Set<String> existing) {
        List<Suggestion> out = new ArrayList<>();
        Set<String> terms = new HashSet<>();
        for (StoredChunk c : source) {
            for (Definition d : Definitions.find(c.content())) {
                if (!terms.add(d.term().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                String front = "What is " + article(d.term()) + "?";
                out.add(new Suggestion(front, d.definition() + ".", new SourceRef(c.materialId(), c.materialTitle(),
                        c.pageFrom()), existing.contains(key(front))));
            }
        }
        return out;
    }

    private static String article(String term) {
        if (term.substring(1).chars().anyMatch(Character::isUpperCase)) {
            return term;
        }
        return Character.toLowerCase(term.charAt(0)) + term.substring(1);
    }

    static String key(String front) {
        return front.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
