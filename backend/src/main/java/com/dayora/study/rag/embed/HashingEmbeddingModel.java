package com.dayora.study.rag.embed;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.AbstractEmbeddingModel;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * E12-03 the embedding model, a Spring AI {@link org.springframework.ai.embedding.EmbeddingModel}. It runs inside
 * the application (Anthropic has no embedding API, and lecture notes then never leave the server): every word stem
 * and every pair of neighbouring stems is hashed into one of {@value #DIMENSIONS} dimensions (the "hashing trick"),
 * weighted by 1 + log(count) and scaled to length 1, so cosine similarity in pgvector measures shared vocabulary.
 * Another Spring AI embedding model (OpenAI, Ollama, ONNX) can replace this bean without changing the callers,
 * as long as the {@code vector(384)} column is migrated to its size.
 */
@Component
public class HashingEmbeddingModel extends AbstractEmbeddingModel {

    public static final int DIMENSIONS = 384;
    private static final float BIGRAM_WEIGHT = 0.6f;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> out = new ArrayList<>();
        List<String> texts = request.getInstructions();
        for (int i = 0; i < texts.size(); i++) {
            out.add(new Embedding(vector(texts.get(i)), i));
        }
        return new EmbeddingResponse(out);
    }

    @Override
    public float[] embed(Document document) {
        return vector(document.getText());
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    public static float[] vector(String text) {
        Map<String, Float> counts = new HashMap<>();
        List<String> stems = TextFeatures.stems(text);
        for (int i = 0; i < stems.size(); i++) {
            counts.merge(stems.get(i), 1f, Float::sum);
            if (i > 0) {
                counts.merge(stems.get(i - 1) + ' ' + stems.get(i), BIGRAM_WEIGHT, Float::sum);
            }
        }
        float[] v = new float[DIMENSIONS];
        counts.forEach((feature, count) -> {
            int h = murmur(feature);
            int index = Math.floorMod(h, DIMENSIONS);
            float sign = (h >>> 31) == 0 ? 1f : -1f;
            float weight = feature.indexOf(' ') > 0 ? BIGRAM_WEIGHT : 1f;
            v[index] += sign * weight * (float) (1 + Math.log(count / weight));
        });
        double norm = 0;
        for (float x : v) {
            norm += x * x;
        }
        if (norm > 0) {
            float scale = (float) (1 / Math.sqrt(norm));
            for (int i = 0; i < v.length; i++) {
                v[i] *= scale;
            }
        }
        return v;
    }

    public static double cosine(float[] a, float[] b) {
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return na == 0 || nb == 0 ? 0 : dot / Math.sqrt(na * nb);
    }

    /** MurmurHash3 (32 bit) of the UTF-8 bytes: stable across JVMs, unlike String.hashCode spreading. */
    static int murmur(String s) {
        byte[] data = s.getBytes(StandardCharsets.UTF_8);
        int h = 0x9747b28c;
        int len = data.length;
        int i = 0;
        while (len - i >= 4) {
            int k = (data[i] & 0xff) | (data[i + 1] & 0xff) << 8 | (data[i + 2] & 0xff) << 16 | (data[i + 3] & 0xff) << 24;
            k *= 0xcc9e2d51;
            k = Integer.rotateLeft(k, 15);
            k *= 0x1b873593;
            h ^= k;
            h = Integer.rotateLeft(h, 13);
            h = h * 5 + 0xe6546b64;
            i += 4;
        }
        int k = 0;
        switch (len - i) {
            case 3:
                k ^= (data[i + 2] & 0xff) << 16;
            case 2:
                k ^= (data[i + 1] & 0xff) << 8;
            case 1:
                k ^= data[i] & 0xff;
                k *= 0xcc9e2d51;
                k = Integer.rotateLeft(k, 15);
                k *= 0x1b873593;
                h ^= k;
            default:
                break;
        }
        h ^= len;
        h ^= h >>> 16;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        h *= 0xc2b2ae35;
        h ^= h >>> 16;
        return h;
    }
}
