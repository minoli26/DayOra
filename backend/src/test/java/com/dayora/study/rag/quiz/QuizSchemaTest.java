package com.dayora.study.rag.quiz;

import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;
import com.dayora.study.rag.quiz.service.QuestionDraft;
import com.dayora.study.rag.quiz.service.QuizSchema;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** E12-04 LLM output is validated against the JSON schema; invalid or ungrounded questions are dropped. */
class QuizSchemaTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static JsonNode q(String json) throws Exception {
        return JSON.readTree(json);
    }

    @Test
    void acceptsValidQuestions() throws Exception {
        assertThat(QuizSchema.violation(q("""
                {"type":"MCQ","question":"Which key links two tables?","options":["Primary key","Foreign key",
                "Candidate key","Super key"],"answer_index":1,"answer":"Foreign key","explanation":"It refers to the primary key of another table.","topic":"Foreign key","source":"S1"}"""), Set.of("S1"))).isEmpty();
        assertThat(QuizSchema.violation(q("""
                {"type":"SHORT","question":"What is a transitive dependency?","answer":"A non-key column depending on another non-key column","explanation":"","topic":"3NF","source":"S2"}"""), Set.of("S1", "S2")))
                .isEmpty();
    }

    @Test
    void rejectsBrokenQuestions() throws Exception {
        Set<String> labels = Set.of("S1");
        String base = "\"question\":\"Which key links two tables?\",\"answer\":\"x\",\"explanation\":\"e\","
                + "\"topic\":\"Keys\"";
        assertThat(QuizSchema.violation(q("{\"type\":\"MCQ\"," + base + ",\"source\":\"S1\",\"options\":[\"a\",\"b\","
                + "\"c\"],\"answer_index\":0}"), labels)).contains("options");
        assertThat(QuizSchema.violation(q("{\"type\":\"MCQ\"," + base + ",\"source\":\"S1\",\"options\":[\"a\",\"b\","
                + "\"c\",\"a\"],\"answer_index\":0}"), labels)).contains("options");
        assertThat(QuizSchema.violation(q("{\"type\":\"MCQ\"," + base + ",\"source\":\"S1\",\"options\":[\"a\",\"b\","
                + "\"c\",\"d\"],\"answer_index\":4}"), labels)).contains("answer_index");
        assertThat(QuizSchema.violation(q("{\"type\":\"SHORT\"," + base + ",\"source\":\"S9\"}"), labels))
                .contains("source");
        assertThat(QuizSchema.violation(q("{\"type\":\"ESSAY\"," + base + ",\"source\":\"S1\"}"), labels))
                .contains("type");
        assertThat(QuizSchema.violation(q("{\"type\":\"SHORT\",\"question\":\"Why?\",\"answer\":\"x\","
                + "\"explanation\":\"\",\"topic\":\"Keys\",\"source\":\"S1\"}"), labels)).contains("length");
    }

    @Test
    @SuppressWarnings("unchecked")
    void parseKeepsOnlyValidQuestionsWithTheirSourceChunk() throws Exception {
        StoredChunk s1 = new StoredChunk(UUID.randomUUID(), UUID.randomUUID(), "Lecture 05", UUID.randomUUID(), 0, 3,
                4, "text");
        JsonNode reply = q("""
                {"questions":[
                 {"type":"MCQ","question":"Which key links two tables?","options":["Primary key","Foreign key",
                  "Candidate key","Super key"],"answer_index":1,"answer":"wrong text","explanation":"e",
                  "topic":"Foreign key","source":"S1"},
                 {"type":"MCQ","question":"Broken question here","options":["a"],"answer_index":0,"answer":"a",
                  "explanation":"e","topic":"x y","source":"S1"},
                 {"type":"SHORT","question":"What is a transitive dependency?","answer":"Non-key on non-key",
                  "explanation":"e","topic":"3NF","source":"S1"}]}""");
        Method parse = Class.forName("com.dayora.study.rag.quiz.service.AiQuizWriter")
                .getDeclaredMethod("parse", JsonNode.class, Map.class, boolean.class);
        parse.setAccessible(true);
        List<QuestionDraft> all = (List<QuestionDraft>) parse.invoke(null, reply, Map.of("S1", s1), true);
        assertThat(all).hasSize(2);
        assertThat(all.get(0).answer()).isEqualTo("Foreign key"); // answer always equals the indexed option
        assertThat(all.get(0).source()).isSameAs(s1);
        assertThat(all.get(0).page()).isEqualTo(3);
        List<QuestionDraft> mcqOnly = (List<QuestionDraft>) parse.invoke(null, reply, Map.of("S1", s1), false);
        assertThat(mcqOnly).extracting(QuestionDraft::kind).containsExactly(Kind.MCQ);
    }
}
