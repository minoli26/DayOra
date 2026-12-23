package com.dayora.study.rag.quiz;

import com.dayora.ai.llm.LlmGateway;
import com.dayora.study.rag.quiz.domain.QuizAnswer.MarkedBy;
import com.dayora.study.rag.quiz.service.ShortAnswerMarker;
import com.dayora.study.rag.quiz.service.ShortAnswerMarker.Item;
import com.dayora.study.rag.quiz.service.ShortAnswerMarker.Mark;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E12-05 short answers: AI-assisted when available, otherwise key-word marking. */
class ShortAnswerMarkerTest {

    private static final String REF = "A non-key column depends on another non-key column";

    @Test
    void keywordsWithoutAi() {
        LlmGateway off = mock(LlmGateway.class);
        ShortAnswerMarker marker = new ShortAnswerMarker(off);
        Map<String, Mark> marks = marker.mark(UUID.randomUUID(), List.of(
                new Item("Q1", "What is a transitive dependency?", REF, "when a non key column depends on another column"),
                new Item("Q2", "What is a transitive dependency?", REF, "a table with two keys")), true);
        assertThat(marks.get("Q1").correct()).isTrue();
        assertThat(marks.get("Q1").by()).isEqualTo(MarkedBy.KEYWORDS);
        assertThat(marks.get("Q2").correct()).isFalse();
    }

    @Test
    void aiMarksAllAnswersInOneRequestAndFallsBackForMissingIds() {
        LlmGateway ai = mock(LlmGateway.class);
        when(ai.enabled()).thenReturn(true);
        when(ai.complete(any(), any())).thenReturn(Optional.of(
                "{\"marks\":[{\"id\":\"Q1\",\"correct\":false,\"feedback\":\"Mention non-key columns.\"}]}"));
        Map<String, Mark> marks = new ShortAnswerMarker(ai).mark(UUID.randomUUID(), List.of(
                new Item("Q1", "q", REF, "something"), new Item("Q2", "q", REF, REF)), true);
        assertThat(marks.get("Q1")).isEqualTo(new Mark(false, MarkedBy.AI, "Mention non-key columns."));
        assertThat(marks.get("Q2").by()).isEqualTo(MarkedBy.KEYWORDS);
        assertThat(marks.get("Q2").correct()).isTrue();
    }
}
