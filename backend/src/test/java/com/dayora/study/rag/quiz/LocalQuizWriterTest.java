package com.dayora.study.rag.quiz;

import com.dayora.study.rag.RagFixtures;
import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.quiz.domain.Quiz.Difficulty;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import com.dayora.study.rag.quiz.service.LocalQuizWriter;
import com.dayora.study.rag.quiz.service.QuestionDraft;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** E12-04 questions without a language model still come only from the notes and keep their source. */
class LocalQuizWriterTest {

    private final UUID material = UUID.randomUUID();
    private final List<StoredChunk> chunks = List.of(
            new StoredChunk(UUID.randomUUID(), material, "Lecture 05", UUID.randomUUID(), 0, 1, 1,
                    String.join(" ", List.of(RagFixtures.NORMALISATION).subList(0, 4))),
            new StoredChunk(UUID.randomUUID(), material, "Lecture 05", UUID.randomUUID(), 1, 2, 2,
                    String.join(" ", List.of(RagFixtures.NORMALISATION).subList(4, 8))));
    private final LocalQuizWriter writer = new LocalQuizWriter();

    @Test
    void buildsValidMultipleChoiceAndShortAnswerQuestions() {
        List<QuestionDraft> qs = writer.write(chunks, 6, Difficulty.HARD, true, 42);
        assertThat(qs).hasSizeBetween(5, 6);
        assertThat(qs).anyMatch(q -> q.kind() == Kind.SHORT);
        for (QuestionDraft q : qs) {
            assertThat(q.source()).isNotNull();
            assertThat(q.page()).isBetween(1, 2);
            assertThat(q.topic()).isNotBlank();
            if (q.kind() == Kind.MCQ) {
                assertThat(q.options()).hasSize(4);
                assertThat(new HashSet<>(q.options())).hasSize(4);
                assertThat(q.options().get(q.correctIndex())).isEqualTo(q.answer());
            } else {
                assertThat(q.options()).isNull();
                assertThat(q.answer()).isNotBlank();
            }
        }
    }

    @Test
    void sameSeedSameQuizAndNoShortAnswersWhenNotWanted() {
        List<QuestionDraft> a = writer.write(chunks, 5, Difficulty.EASY, false, 7);
        List<QuestionDraft> b = writer.write(chunks, 5, Difficulty.EASY, false, 7);
        assertThat(a).isEqualTo(b);
        assertThat(a).allMatch(q -> q.kind() == Kind.MCQ);
    }

    @Test
    void wrongOptionsAreOtherTermsFromTheNotes() {
        QuestionDraft q = writer.write(chunks, 3, Difficulty.EASY, false, 1).get(0);
        String notes = String.join(" ", RagFixtures.NORMALISATION).toLowerCase();
        assertThat(q.options()).allMatch(o -> notes.contains(o.toLowerCase().split(" \\(")[0]));
    }
}
