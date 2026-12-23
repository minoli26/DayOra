package com.dayora.study.rag;

import com.dayora.study.rag.embed.HashingEmbeddingModel;
import com.dayora.study.rag.index.ChunkStore;
import com.dayora.study.rag.index.ChunkStore.Hit;
import com.dayora.study.rag.index.Retriever;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E12-03 hybrid retrieval keeps long chunks that contain the question's key words. */
class RetrieverTest {

    private final ChunkStore store = mock(ChunkStore.class);
    private final Retriever retriever = new Retriever(new HashingEmbeddingModel(), store, 0.12);

    private static Hit hit(String text, double similarity) {
        return new Hit(UUID.randomUUID(), UUID.randomUUID(), "L", UUID.randomUUID(), 0, 1, 1, text, similarity);
    }

    @Test
    void keepsSimilarChunksAndLongChunksWithTheKeyWords() {
        String longChunk = "Many patterns. ".repeat(50) + "A circuit breaker stops calling a failing service.";
        when(store.search(any(), any(), any(), any(), anyInt())).thenReturn(List.of(
                hit("Circuit breakers protect services", 0.40),
                hit(longChunk, 0.07),
                hit("Nothing related at all here", 0.05),
                hit("A breaker in a kitchen", 0.06)));
        List<Hit> found = retriever.search(UUID.randomUUID(), "What is a circuit breaker?", null, null, 5);
        assertThat(found).extracting(Hit::content).containsExactly("Circuit breakers protect services", longChunk);
    }

    @Test
    void questionsWithoutContentWordsFindNothing() {
        assertThat(retriever.search(UUID.randomUUID(), "what is it?", null, null, 5)).isEmpty();
        assertThat(retriever.search(UUID.randomUUID(), " ", null, null, 5)).isEmpty();
    }
}
