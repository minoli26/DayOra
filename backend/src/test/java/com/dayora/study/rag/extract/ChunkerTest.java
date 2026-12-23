package com.dayora.study.rag.extract;

import com.dayora.study.rag.extract.Chunker.Chunk;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** E12-02 chunks of about 500 tokens with overlap and page references. */
class ChunkerTest {

    private static String sentences(int count, String prefix) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(prefix).append(i).append(" has eight words in this sentence. ");
        }
        return sb.toString().strip();
    }

    @Test
    void defaultSettingsGiveAbout500TokensWithOverlap() {
        Chunker chunker = new Chunker(380, 60);
        List<PageText> pages = new ArrayList<>();
        for (int p = 1; p <= 5; p++) {
            pages.add(new PageText(p, sentences(40, "p" + p + "s"))); // 320 words a page
        }
        List<Chunk> chunks = chunker.split(pages);
        assertThat(chunks).hasSizeGreaterThan(4);
        for (Chunk c : chunks.subList(0, chunks.size() - 1)) {
            assertThat(c.tokens()).isBetween(350, 510);
            assertThat(c.text()).endsWith("sentence.");
        }
        // pages are kept: the first chunk starts on page 1 and spans into page 2
        assertThat(chunks.get(0).pageFrom()).isEqualTo(1);
        assertThat(chunks.get(0).pageTo()).isEqualTo(2);
        assertThat(chunks.get(chunks.size() - 1).pageTo()).isEqualTo(5);
        // consecutive chunks overlap
        String tail = chunks.get(0).text().substring(chunks.get(0).text().length() - 40);
        assertThat(chunks.get(1).text()).contains(tail.substring(tail.indexOf(' ') + 1));
        assertThat(chunks).extracting(Chunk::seq).startsWith(0, 1, 2);
    }

    @Test
    void shortTextIsOneChunkAndEmptyPagesAreSkipped() {
        Chunker chunker = new Chunker(380, 60);
        List<Chunk> chunks = chunker.split(List.of(new PageText(1, ""), new PageText(2, "A short note.")));
        assertThat(chunks).singleElement().satisfies(c -> {
            assertThat(c.pageFrom()).isEqualTo(2);
            assertThat(c.text()).isEqualTo("A short note.");
        });
        assertThat(chunker.split(List.of())).isEmpty();
    }

    @Test
    void rejectsBadSettings() {
        assertThatThrownBy(() -> new Chunker(10, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Chunker(100, 60)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tokenEstimate() {
        assertThat(Chunker.tokens(380)).isEqualTo(507);
    }
}
