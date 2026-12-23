package com.dayora.study.rag.embed;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** E12-03 the embedding model gives unit vectors whose cosine similarity follows shared meaning words. */
class HashingEmbeddingModelTest {

    private final HashingEmbeddingModel model = new HashingEmbeddingModel();

    @Test
    void vectorsHave384DimensionsAndLengthOne() {
        float[] v = model.embed("A primary key uniquely identifies each row");
        assertThat(v).hasSize(384);
        double norm = 0;
        for (float x : v) {
            norm += x * x;
        }
        assertThat(norm).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-5));
        assertThat(model.dimensions()).isEqualTo(384);
    }

    @Test
    void relatedTextIsMoreSimilarThanUnrelatedText() {
        float[] question = model.embed("What does a foreign key reference?");
        float[] related = model.embed("A foreign key is a column that refers to the primary key of another table.");
        float[] unrelated = model.embed("A binary heap keeps the smallest element at the root of the tree.");
        double rel = HashingEmbeddingModel.cosine(question, related);
        double unrel = HashingEmbeddingModel.cosine(question, unrelated);
        assertThat(rel).isGreaterThan(0.25);
        assertThat(unrel).isLessThan(0.12);
    }

    @Test
    void wordFormsMatch() {
        assertThat(TextFeatures.stems("dependencies normalised tables"))
                .isEqualTo(TextFeatures.stems("dependency normalise table"));
    }

    @Test
    void batchRequestKeepsOrderAndIsDeterministic() {
        var res = model.call(new EmbeddingRequest(List.of("hash table", "binary tree"), null));
        assertThat(res.getResults()).hasSize(2);
        assertThat(res.getResults().get(0).getOutput()).isEqualTo(model.embed("hash table"));
        assertThat(res.getResults().get(1).getIndex()).isEqualTo(1);
        assertThat(model.embed("")).containsOnly(0f);
    }
}
