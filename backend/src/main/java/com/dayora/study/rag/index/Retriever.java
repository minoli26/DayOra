package com.dayora.study.rag.index;

import com.dayora.study.rag.embed.TextFeatures;
import com.dayora.study.rag.index.ChunkStore.Hit;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * E12-03 hybrid retrieval by module, materials or topic. pgvector returns the nearest chunks by cosine distance;
 * a chunk is kept when it is similar enough, or when it contains most of the question's key words (a short
 * question has a low cosine to a long chunk even when the chunk answers it). Results are ranked by both.
 */
@Component
public class Retriever {

    /** Share of the question's key words a chunk must contain to be kept despite a low cosine similarity. */
    static final double KEYWORD_COVERAGE = 0.6;
    private static final int CANDIDATES = 4;

    private final EmbeddingModel embeddings;
    private final ChunkStore store;
    private final double minSimilarity;

    public Retriever(EmbeddingModel embeddings, ChunkStore store,
                     @Value("${dayora.rag.min-similarity:0.12}") double minSimilarity) {
        this.embeddings = embeddings;
        this.store = store;
        this.minSimilarity = minSimilarity;
    }

    public List<Hit> search(UUID userId, String query, UUID moduleId, List<UUID> materialIds, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        Set<String> terms = new HashSet<>(TextFeatures.stems(query));
        if (terms.isEmpty()) {
            return List.of();
        }
        float[] q = embeddings.embed(query);
        List<Hit> candidates = store.search(userId, q, moduleId, materialIds, Math.max(limit * CANDIDATES, 20));
        return candidates.stream()
                .map(h -> new Ranked(h, coverage(terms, h.content())))
                .filter(r -> r.hit().similarity() >= minSimilarity
                        || (r.coverage() >= KEYWORD_COVERAGE && r.hit().similarity() >= minSimilarity / 4))
                .sorted(Comparator.comparingDouble(Ranked::score).reversed())
                .limit(limit)
                .map(Ranked::hit)
                .toList();
    }

    /** Share of the query's key words that appear in the text. */
    static double coverage(Set<String> terms, String text) {
        Set<String> words = new HashSet<>(TextFeatures.stems(text));
        long found = terms.stream().filter(words::contains).count();
        return found / (double) terms.size();
    }

    public double minSimilarity() {
        return minSimilarity;
    }

    private record Ranked(Hit hit, double coverage) {
        double score() {
            return hit.similarity() + 0.5 * coverage;
        }
    }
}
