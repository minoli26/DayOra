package com.dayora.study.rag.extract;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * E12-02 splits extracted pages into overlapping chunks of about 500 tokens (a token is about 0.75 English
 * words, so {@code chunk-words: 380} ≈ 505 tokens). A chunk prefers to end at the end of a sentence and keeps the
 * first and last page it came from, so every quiz question and answer can show its source page.
 */
@Component
public class Chunker {

    public record Chunk(int seq, int pageFrom, int pageTo, String text, int tokens) {
    }

    private final int size;
    private final int overlap;

    public Chunker(@Value("${dayora.rag.chunk-words:380}") int size, @Value("${dayora.rag.overlap-words:60}") int overlap) {
        if (size < 20 || overlap < 0 || overlap >= size / 2) {
            throw new IllegalArgumentException("chunk-words must be at least 20 and overlap less than half of it");
        }
        this.size = size;
        this.overlap = overlap;
    }

    /** Estimated tokens of a text: about 4 tokens for every 3 words. */
    public static int tokens(int words) {
        return (int) Math.round(words * 4 / 3.0);
    }

    public List<Chunk> split(List<PageText> pages) {
        List<String> words = new ArrayList<>();
        List<Integer> pageOf = new ArrayList<>();
        for (PageText p : pages) {
            if (p.text() == null || p.text().isBlank()) {
                continue;
            }
            for (String line : p.text().split("\n")) {
                String[] ws = line.trim().split("\\s+");
                for (int i = 0; i < ws.length; i++) {
                    if (ws[i].isEmpty()) {
                        continue;
                    }
                    // a line end without punctuation (headings, bullets) still ends a sentence
                    boolean lastOfLine = i == ws.length - 1;
                    words.add(lastOfLine && !endsSentence(ws[i]) ? ws[i] + "\n" : ws[i]);
                    pageOf.add(p.page());
                }
            }
        }
        List<Chunk> chunks = new ArrayList<>();
        int start = 0;
        int n = words.size();
        while (start < n) {
            int end = Math.min(n, start + size);
            if (end < n) {
                int floor = start + (int) (size * 0.7);
                for (int i = end; i > floor; i--) {
                    if (endsSentence(words.get(i - 1))) {
                        end = i;
                        break;
                    }
                }
            }
            StringBuilder text = new StringBuilder();
            for (int i = start; i < end; i++) {
                String w = words.get(i);
                text.append(w);
                if (!w.endsWith("\n")) {
                    text.append(' ');
                }
            }
            chunks.add(new Chunk(chunks.size(), pageOf.get(start), pageOf.get(end - 1),
                    text.toString().replaceAll("\n+", "\n").strip(), tokens(end - start)));
            if (end >= n) {
                break;
            }
            start = Math.max(start + 1, end - overlap);
        }
        return chunks;
    }

    static boolean endsSentence(String word) {
        String w = word.strip();
        return w.endsWith(".") || w.endsWith("?") || w.endsWith("!") || w.endsWith(":") || word.endsWith("\n");
    }
}
