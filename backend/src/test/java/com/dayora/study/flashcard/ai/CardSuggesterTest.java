package com.dayora.study.flashcard.ai;

import com.dayora.study.flashcard.ai.CardSuggester.Suggestion;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** E13-02 card suggestions are grounded in the notes and marked when the deck already has them. */
class CardSuggesterTest {

    private final StoredChunk chunk = new StoredChunk(UUID.randomUUID(), UUID.randomUUID(), "Lecture 06",
            UUID.randomUUID(), 0, 3, 3, "A hash table is a data structure that maps keys to values. "
            + "A collision happens when two different keys map to one bucket. "
            + "The load factor is the number of entries divided by the number of buckets.");

    @Test
    void definitionsBecomeCardsWithTheirPage() {
        List<Suggestion> cards = CardSuggester.fromDefinitions(List.of(chunk), Set.of("what is load factor?"));
        assertThat(cards).extracting(Suggestion::front).containsExactly("What is hash table?", "What is load factor?");
        assertThat(cards.get(0).back()).isEqualTo("A data structure that maps keys to values.");
        assertThat(cards.get(0).source().page()).isEqualTo(3);
        assertThat(cards.get(0).duplicate()).isFalse();
        assertThat(cards.get(1).duplicate()).isTrue();
    }

    @Test
    void aiCardsNeedAKnownSourceAndSensibleLengths() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"cards":[
                 {"front":"What is a collision?","back":"Two keys mapped to the same bucket.","source":"S1"},
                 {"front":"Made up","back":"No source given","source":"S7"},
                 {"front":"","back":"x","source":"S1"},
                 {"front":"What is a hash table?","back":"Maps keys to values.","source":"S1"}]}""");
        List<Suggestion> cards = CardSuggester.parse(json, Map.of("S1", chunk), Set.of("what is a hash table?"));
        assertThat(cards).extracting(Suggestion::front).containsExactly("What is a collision?", "What is a hash table?");
        assertThat(cards.get(0).source().title()).isEqualTo("Lecture 06");
        assertThat(cards.get(1).duplicate()).isTrue();
    }

    @Test
    void duplicateCheckIgnoresCaseAndSpaces() {
        assertThat(CardSuggester.key("  What is  a Heap? ")).isEqualTo("what is a heap?");
    }
}
