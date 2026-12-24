package com.dayora.study.rag;

import com.dayora.common.storage.StorageService;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * E12-02 to E12-07 end to end on PostgreSQL + pgvector: index a lecture PDF, search it, ask it, generate and take
 * a quiz, get mistake flashcards and weak topics, re-index on replace and delete. No LLM key in tests, so the
 * no-AI paths run. Object storage is mocked (S3 is not part of the test setup).
 */
class RagIT extends AbstractIntegrationTest {

    @MockitoBean
    StorageService storage;
    @Autowired
    EmbeddingModel embeddings;
    @Autowired
    JdbcTemplate jdbc;

    private TestUser user;
    private String moduleId;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        String sem = call(user, post("/api/semesters"), Map.of("name", "S1", "startDate",
                LocalDate.now().minusWeeks(2).toString(), "endDate", LocalDate.now().plusWeeks(10).toString()), 201)
                .get("id").asText();
        moduleId = call(user, post("/api/modules"), Map.of("semesterId", sem, "code", "IT2040", "name",
                "Database Systems", "credits", 3), 201).get("id").asText();
    }

    private JsonNode call(TestUser as, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(as.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private String addMaterial(String key, byte[] pdf) throws Exception {
        when(storage.read(eq(user.id()), eq(key), anyLong())).thenReturn(pdf);
        String id = call(user, post("/api/modules/" + moduleId + "/materials"), Map.of("key", key, "fileName",
                "Lecture 05.pdf", "contentType", "application/pdf", "size", pdf.length, "weekNo", 5), 201)
                .get("id").asText();
        // indexing also starts in the background after upload; run it now to make the test deterministic
        JsonNode info = call(user, post("/api/materials/" + id + "/index"), null, 200);
        assertThat(info.get("status").asText()).isEqualTo("READY");
        return id;
    }

    /** The nearest-neighbour index covers all users: many closer notes of other people must not push mine out. */
    @Test
    void notesOfOthersDoNotHideMine() throws Exception {
        addMaterial("users/" + user.id() + "/materials/mine.pdf", RagFixtures.pdf(RagFixtures.NORMALISATION));
        String question = "What is a foreign key?";
        StringBuilder v = new StringBuilder("[");
        for (float f : embeddings.embed(question)) {
            v.append(v.length() > 1 ? "," : "").append(f);
        }
        TestUser other = TestUsers.register(mvc);
        String sem = call(other, post("/api/semesters"), Map.of("name", "S1", "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusWeeks(10).toString()), 201).get("id").asText();
        UUID module = UUID.fromString(call(other, post("/api/modules"), Map.of("semesterId", sem, "code", "X1", "name",
                "X", "credits", 3), 201).get("id").asText());
        jdbc.update("""
                with l as (insert into lecture_materials (user_id, module_id, title, kind, file_key, file_name, content_type, size_bytes)
                           values (?, ?, 'Other', 'PDF', ?, 'x.pdf', 'application/pdf', 1) returning id)
                insert into document_chunks (user_id, material_id, module_id, seq, page_from, page_to, content, token_count, embedding)
                select ?, l.id, ?, n, 1, 1, 'foreign key', 2, ?::vector from l, generate_series(1, 4000) n""",
                other.id(), module, "users/" + other.id() + "/x", other.id(), module, v.append("]").toString());
        jdbc.execute("analyze document_chunks");
        JsonNode answer = call(user, post("/api/notes/ask"), Map.of("question", question), 200);
        assertThat(answer.get("found").asBoolean()).isTrue();
    }

    @Test
    void indexSearchAskQuizAndFlashcards() throws Exception {
        String[] page2 = List.of(RagFixtures.NORMALISATION).subList(4, 8).toArray(String[]::new);
        String[] page1 = List.of(RagFixtures.NORMALISATION).subList(0, 4).toArray(String[]::new);
        String key = "users/" + user.id() + "/materials/a-lecture.pdf";
        String material = addMaterial(key, RagFixtures.pdf(page1, page2));

        JsonNode indexes = call(user, get("/api/materials/indexes?moduleId=" + moduleId), null, 200);
        assertThat(indexes).singleElement().satisfies(i -> {
            assertThat(i.get("status").asText()).isEqualTo("READY");
            assertThat(i.get("pages").asInt()).isEqualTo(2);
            assertThat(i.get("chunks").asInt()).isGreaterThan(0);
        });

        // E12-03 similarity search by module
        JsonNode hits = call(user, post("/api/notes/search"), Map.of("query", "transitive dependency third normal form",
                "moduleId", moduleId), 200);
        assertThat(hits).isNotEmpty();
        assertThat(hits.get(0).get("title").asText()).isEqualTo("Lecture 05");

        // E12-07 answers with source file and page; unrelated questions are "not found"
        JsonNode answer = call(user, post("/api/notes/ask"), Map.of("question", "What is a foreign key?"), 200);
        assertThat(answer.get("found").asBoolean()).isTrue();
        assertThat(answer.get("answer").asText()).containsIgnoringCase("foreign key is a column");
        assertThat(answer.get("sources").get(0).get("title").asText()).isEqualTo("Lecture 05");
        assertThat(answer.get("sources").get(0).get("pageFrom").asInt()).isEqualTo(1);
        JsonNode none = call(user, post("/api/notes/ask"), Map.of("question",
                "How does photosynthesis use chlorophyll and sunlight?"), 200);
        assertThat(none.get("found").asBoolean()).isFalse();
        assertThat(none.get("answer").asText()).contains("couldn't find this in your notes");

        // E12-04 generate: count and difficulty selectable, each question keeps its source page
        JsonNode quiz = call(user, post("/api/quizzes"), Map.of("moduleId", moduleId, "count", 5, "difficulty",
                "HARD", "shortAnswers", true), 201);
        assertThat(quiz.get("generatedBy").asText()).isEqualTo("LOCAL");
        JsonNode questions = quiz.get("questions");
        assertThat(questions.size()).isBetween(3, 5);
        for (JsonNode q : questions) {
            assertThat(q.has("answer")).isFalse();
            assertThat(q.has("correctIndex")).isFalse();
            assertThat(q.get("source").get("materialId").asText()).isEqualTo(material);
            assertThat(q.get("source").get("page").asInt()).isBetween(1, 2);
        }
        call(user, post("/api/quizzes"), Map.of("moduleId", moduleId, "count", 50), 400);
        call(user, post("/api/quizzes"), Map.of("moduleId", moduleId, "topic", "photosynthesis chlorophyll"), 400);

        // E12-05 all wrong: MCQ auto-graded, short answers by key words, score in history
        List<Map<String, Object>> answers = new ArrayList<>();
        for (JsonNode q : questions) {
            Map<String, Object> a = new HashMap<>(Map.of("questionId", q.get("id").asText()));
            if (q.get("kind").asText().equals("MCQ")) {
                a.put("choiceIndex", 0);
            } else {
                a.put("text", "no idea");
            }
            answers.add(a);
        }
        String quizId = quiz.get("id").asText();
        JsonNode result = call(user, post("/api/quizzes/" + quizId + "/attempts"), Map.of("answers", answers), 201);
        int total = result.get("total").asInt();
        int wrong = total - result.get("correct").asInt();
        assertThat(wrong).isGreaterThan(0);
        for (JsonNode item : result.get("items")) {
            assertThat(item.get("answer").asText()).isNotBlank();
            assertThat(item.get("source").get("title").asText()).isEqualTo("Lecture 05");
        }
        // E12-06 wrong answers became flashcards in the module's mistakes deck
        assertThat(result.get("cardsCreated").asInt()).isEqualTo(wrong);
        String deck = result.get("mistakesDeckId").asText();
        assertThat(call(user, get("/api/decks/" + deck + "/cards"), null, 200)).hasSize(wrong);
        JsonNode again = call(user, post("/api/quizzes/" + quizId + "/attempts"), Map.of("answers", answers), 201);
        assertThat(again.get("cardsCreated").asInt()).isZero();
        assertThat(call(user, get("/api/decks/" + deck + "/cards"), null, 200)).hasSize(wrong);

        // self-marking a short answer changes the score
        for (JsonNode item : again.get("items")) {
            if (item.get("kind").asText().equals("SHORT")) {
                JsonNode marked = call(user, put("/api/quiz-answers/" + item.get("answerId").asText()),
                        Map.of("correct", true), 200);
                assertThat(marked.get("correct").asInt()).isEqualTo(again.get("correct").asInt() + 1);
                break;
            }
        }
        JsonNode history = call(user, get("/api/quiz-attempts?moduleId=" + moduleId), null, 200);
        assertThat(history).hasSize(2);
        assertThat(call(user, get("/api/quizzes?moduleId=" + moduleId), null, 200).get(0).get("attempts").asInt())
                .isEqualTo(2);

        JsonNode weak = call(user, get("/api/modules/" + moduleId + "/weak-topics"), null, 200);
        assertThat(weak).isNotEmpty();
        assertThat(weak.get(0).get("accuracy").asDouble()).isLessThan(0.6);
        assertThat(weak.get(0).get("source").get("title").asText()).isEqualTo("Lecture 05");

        // another user sees none of it
        TestUser other = TestUsers.register(mvc);
        call(other, get("/api/quizzes/" + quizId), null, 404);
        assertThat(call(other, post("/api/notes/search"), Map.of("query", "foreign key"), 200)).isEmpty();
        call(other, post("/api/materials/" + material + "/index"), null, 404);
    }

    @Test
    void replaceAndDeleteReindex() throws Exception {
        String key = "users/" + user.id() + "/materials/b-lecture.pdf";
        String material = addMaterial(key, RagFixtures.pdf(RagFixtures.NORMALISATION));
        assertThat(call(user, post("/api/notes/search"), Map.of("query", "foreign key primary key"), 200)).isNotEmpty();

        String newKey = "users/" + user.id() + "/materials/c-heaps.pdf";
        when(storage.read(eq(user.id()), eq(newKey), anyLong())).thenReturn(RagFixtures.pdf(new String[]{
                "A binary heap is a complete binary tree in which every parent is smaller than its children.",
                "A priority queue is an abstract data type that removes the element with the highest priority."}));
        call(user, put("/api/materials/" + material + "/file"), Map.of("key", newKey, "fileName", "Heaps.pdf",
                "contentType", "application/pdf", "size", 2000), 200);
        call(user, post("/api/materials/" + material + "/index"), null, 200);
        assertThat(call(user, post("/api/notes/search"), Map.of("query", "foreign key primary key"), 200)).isEmpty();
        assertThat(call(user, post("/api/notes/search"), Map.of("query", "binary heap priority queue"), 200))
                .isNotEmpty();

        call(user, delete("/api/materials/" + material), null, 204);
        assertThat(call(user, post("/api/notes/search"), Map.of("query", "binary heap priority queue"), 200)).isEmpty();
        assertThat(call(user, get("/api/materials/indexes"), null, 200)).isEmpty();
        JsonNode noNotes = call(user, post("/api/quizzes"), Map.of("moduleId", moduleId), 400);
        assertThat(noNotes.get("code").asText()).isEqualTo("NO_INDEXED_MATERIALS");
    }
}
