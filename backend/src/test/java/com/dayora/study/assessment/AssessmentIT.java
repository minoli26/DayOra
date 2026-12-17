package com.dayora.study.assessment;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E10-01 .. E10-05 end to end. */
class AssessmentIT extends AbstractIntegrationTest {

    private TestUser user;
    private String moduleId;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        LocalDate today = LocalDate.now();
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate", today.minusWeeks(4).toString(),
                "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        moduleId = call(post("/api/modules"), Map.of("semesterId", sem, "code", "SE2020", "name", "Architecture",
                "credits", 3), 201).get("id").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private Map<String, Object> assignment(String title, Instant due) {
        return new HashMap<>(Map.of("moduleId", moduleId, "title", title, "dueAt", due.toString(), "weight", 30,
                "effortHours", 12, "difficulty", 4));
    }

    @Test
    void assignmentLifecycleWithStatusHistoryAndGrading() throws Exception {
        JsonNode a = call(post("/api/assignments"), assignment("Design report", Instant.now().plus(Duration.ofHours(30))), 201);
        String id = a.get("id").asText();
        assertThat(a.get("status").asText()).isEqualTo("NOT_STARTED");
        assertThat(a.get("urgency").asText()).isEqualTo("CRITICAL");
        assertThat(a.at("/module/code").asText()).isEqualTo("SE2020");
        assertThat(a.get("difficulty").asInt()).isEqualTo(4);

        call(post("/api/assignments/" + id + "/status"), Map.of("status", "IN_PROGRESS"), 200);
        JsonNode submitted = call(post("/api/assignments/" + id + "/status"), Map.of("status", "SUBMITTED"), 200);
        assertThat(submitted.get("submittedAt").isNull()).isFalse();
        assertThat(submitted.get("progress").asInt()).isEqualTo(100);
        call(post("/api/assignments/" + id + "/status"), Map.of("status", "GRADED"), 400);
        call(post("/api/assignments/" + id + "/grade"), Map.of("marks", 120), 400);

        JsonNode graded = call(post("/api/assignments/" + id + "/grade"), Map.of("marks", 72, "maxMarks", 80,
                "feedback", "Well argued"), 200);
        assertThat(graded.get("status").asText()).isEqualTo("GRADED");
        assertThat(graded.get("percent").decimalValue()).isEqualByComparingTo("90.0");
        assertThat(graded.get("feedback").asText()).isEqualTo("Well argued");

        JsonNode history = call(get("/api/assignments/" + id + "/history"), null, 200);
        assertThat(history.findValuesAsText("to")).containsExactly("NOT_STARTED", "IN_PROGRESS", "SUBMITTED", "GRADED");
        assertThat(call(get("/api/assignments?status=GRADED"), null, 200)).hasSize(1);
        assertThat(call(get("/api/assignments?status=NOT_STARTED"), null, 200)).isEmpty();
    }

    @Test
    void subtasksTrackProgressAndStartTheAssignment() throws Exception {
        String id = call(post("/api/assignments"), assignment("Essay", Instant.now().plus(Duration.ofDays(10))), 201)
                .get("id").asText();
        JsonNode a = null;
        for (String step : List.of("Outline", "Draft", "Proofread")) {
            a = call(post("/api/assignments/" + id + "/subtasks"), Map.of("title", step), 201);
        }
        assertThat(a.get("subtasksTotal").asInt()).isEqualTo(3);
        String first = a.at("/subtasks/0/id").asText();
        JsonNode ticked = call(put("/api/assignment-subtasks/" + first), Map.of("title", "Outline", "done", true), 200);
        assertThat(ticked.get("progress").asInt()).isEqualTo(33);
        assertThat(ticked.get("status").asText()).isEqualTo("IN_PROGRESS");
        JsonNode removed = call(delete("/api/assignment-subtasks/" + ticked.at("/subtasks/2/id").asText()), null, 200);
        assertThat(removed.get("progress").asInt()).isEqualTo(50);
    }

    @Test
    void examsTopicsResultsAndDeadlines() throws Exception {
        Instant examAt = Instant.now().plus(Duration.ofDays(5));
        JsonNode exam = call(post("/api/exams"), Map.of("moduleId", moduleId, "title", "Final", "examType", "FINAL",
                "startsAt", examAt.toString(), "durationMinutes", 120, "venue", "Hall 1", "weight", 60,
                "topics", List.of("Patterns", "Microservices")), 201);
        String examId = exam.get("id").asText();
        assertThat(exam.get("topicsTotal").asInt()).isEqualTo(2);
        assertThat(exam.get("urgency").asText()).isEqualTo("SOON");
        JsonNode covered = call(put("/api/exam-topics/" + exam.at("/topics/0/id").asText()),
                Map.of("title", "Patterns", "covered", true), 200);
        assertThat(covered.get("readiness").asInt()).isEqualTo(50);
        call(post("/api/exams/" + examId + "/topics"), Map.of("title", "Past papers"), 201);

        call(post("/api/assignments"), assignment("Late one", Instant.now().minus(Duration.ofDays(1))), 201);
        call(post("/api/assignments"), assignment("Far away", Instant.now().plus(Duration.ofDays(60))), 201);
        JsonNode deadlines = call(get("/api/deadlines?days=14"), null, 200);
        assertThat(deadlines.findValuesAsText("title")).containsExactly("Late one", "Final");
        assertThat(deadlines.get(0).get("urgency").asText()).isEqualTo("OVERDUE");
        assertThat(deadlines.get(1).get("kind").asText()).isEqualTo("EXAM");

        JsonNode result = call(post("/api/exams/" + examId + "/result"), Map.of("marks", 68), 200);
        assertThat(result.get("percent").decimalValue()).isEqualByComparingTo("68.0");

        // The module page shows the next deadline from this epic.
        JsonNode detail = call(get("/api/modules/" + moduleId), null, 200);
        assertThat(detail.get("summary").findValuesAsText("label")).contains("Next deadline", "Assignments done");
    }

    @Test
    void cannotUseAnotherUsersModule() throws Exception {
        user = TestUsers.register(mvc);
        call(post("/api/assignments"), assignment("Hack", Instant.now().plus(Duration.ofDays(1))), 404);
    }
}
