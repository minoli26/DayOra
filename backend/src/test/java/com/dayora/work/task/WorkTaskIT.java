package com.dayora.work.task;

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
import java.util.ArrayList;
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

/** E15-01 .. E15-05 end to end. */
class WorkTaskIT extends AbstractIntegrationTest {

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private Map<String, Object> task(String title, Object... kv) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", title);
        m.put("priority", "MEDIUM");
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private List<String> titles(JsonNode arr) {
        List<String> out = new ArrayList<>();
        arr.forEach(n -> out.add(n.get("title").asText()));
        return out;
    }

    @Test
    void projectsTasksFiltersAndSubtasks() throws Exception {
        String pid = call(post("/api/projects"), Map.of("name", "Freelance site", "color", "#0EA5E9"), 201).get("id").asText();
        call(post("/api/projects"), Map.of("name", "freelance SITE"), 409);
        call(post("/api/projects"), Map.of("name", "Bad colour", "color", "blue"), 400);

        Instant now = Instant.now();
        JsonNode a = call(post("/api/tasks"), task("Build gallery", "projectId", pid, "priority", "HIGH",
                "dueAt", now.plus(Duration.ofDays(1)).toString(), "estimateMinutes", 300, "tags", List.of("#Frontend", "client", "client"),
                "important", true), 201);
        assertThat(a.get("tags").toString()).isEqualTo("[\"client\",\"frontend\"]");
        assertThat(a.get("project").get("color").asText()).isEqualTo("#0ea5e9");
        assertThat(a.get("quadrant").asText()).isEqualTo("DO");
        assertThat(a.get("effectiveUrgent").asBoolean()).isTrue();

        call(post("/api/tasks"), task("Send invoice", "projectId", pid, "priority", "URGENT",
                "dueAt", now.minus(Duration.ofHours(3)).toString()), 201);
        call(post("/api/tasks"), task("Compare hosting", "priority", "LOW"), 201);
        call(post("/api/tasks"), task("x", "estimateMinutes", 0), 400);
        call(post("/api/tasks"), task("Someone else's", "projectId", "00000000-0000-0000-0000-000000000001"), 404);

        assertThat(titles(call(get("/api/tasks").param("sort", "due"), null, 200)))
                .containsExactly("Send invoice", "Build gallery", "Compare hosting");
        assertThat(titles(call(get("/api/tasks").param("sort", "priority"), null, 200)))
                .containsExactly("Send invoice", "Build gallery", "Compare hosting");
        assertThat(titles(call(get("/api/tasks").param("projectId", pid).param("tag", "FRONTEND"), null, 200)))
                .containsExactly("Build gallery");
        assertThat(titles(call(get("/api/tasks").param("due", "overdue"), null, 200))).containsExactly("Send invoice");
        assertThat(titles(call(get("/api/tasks").param("q", "HOSTING"), null, 200))).containsExactly("Compare hosting");
        call(get("/api/tasks").param("due", "someday"), null, 400);

        String id = a.get("id").asText();
        JsonNode withSub = call(post("/api/tasks/" + id + "/subtasks"), Map.of("title", "Lightbox"), 201);
        assertThat(withSub.get("subtasksTotal").asInt()).isEqualTo(1);
        String subId = withSub.get("subtasks").get(0).get("id").asText();
        call(post("/api/tasks/" + subId + "/subtasks"), Map.of("title", "Too deep"), 400);
        call(post("/api/tasks/" + subId + "/done"), Map.of("done", true), 200);
        JsonNode parent = call(get("/api/tasks/" + id), null, 200);
        assertThat(parent.get("subtasksDone").asInt()).isEqualTo(1);
        assertThat(parent.get("status").asText()).isEqualTo("IN_PROGRESS");
        // Subtasks never show up as top-level rows.
        assertThat(call(get("/api/tasks"), null, 200).size()).isEqualTo(3);

        JsonNode project = call(get("/api/projects"), null, 200).get(0);
        assertThat(project.get("totalTasks").asInt()).isEqualTo(2);
        assertThat(project.get("overdueTasks").asInt()).isEqualTo(1);
        call(post("/api/tasks/" + id + "/done"), Map.of("done", true), 200);
        project = call(get("/api/projects"), null, 200).get(0);
        assertThat(project.get("progress").asInt()).isEqualTo(50);

        call(post("/api/projects/" + pid + "/archive"), null, 200);
        assertThat(call(get("/api/projects"), null, 200).size()).isZero();
        assertThat(call(get("/api/projects").param("archived", "true"), null, 200).size()).isEqualTo(1);
        call(delete("/api/projects/" + pid), null, 204);
        JsonNode kept = call(get("/api/tasks/" + id), null, 200);
        assertThat(kept.get("project").isNull()).isTrue();
        assertThat(kept.get("subtasks").get(0).get("title").asText()).isEqualTo("Lightbox");
    }

    @Test
    void kanbanMovesAndMatrix() throws Exception {
        String a = call(post("/api/tasks"), task("A"), 201).get("id").asText();
        String b = call(post("/api/tasks"), task("B"), 201).get("id").asText();
        String c = call(post("/api/tasks"), task("C", "status", "IN_PROGRESS"), 201).get("id").asText();

        // Move B to the top of "In progress".
        JsonNode moved = call(post("/api/tasks/" + b + "/move"), Map.of("status", "IN_PROGRESS", "index", 0), 200);
        assertThat(moved.get("status").asText()).isEqualTo("IN_PROGRESS");
        List<String> lane = new ArrayList<>();
        call(get("/api/tasks").param("status", "IN_PROGRESS"), null, 200).forEach(n -> lane.add(n.get("sortOrder").asInt() + n.get("title").asText()));
        assertThat(lane).containsExactlyInAnyOrder("0B", "1C");

        JsonNode done = call(post("/api/tasks/" + a + "/move"), Map.of("status", "DONE"), 200);
        assertThat(done.get("completedAt").isNull()).isFalse();
        JsonNode reopened = call(post("/api/tasks/" + a + "/move"), Map.of("status", "TODO"), 200);
        assertThat(reopened.get("completedAt").isNull()).isTrue();
        call(post("/api/tasks/" + a + "/move"), Map.of("status", "SOMEWHERE"), 400);

        JsonNode q = call(post("/api/tasks/" + c + "/quadrant"), Map.of("quadrant", "DELEGATE"), 200);
        assertThat(q.get("important").asBoolean()).isFalse();
        assertThat(q.get("urgent").asBoolean()).isTrue();
        assertThat(q.get("quadrant").asText()).isEqualTo("DELEGATE");

        Map<String, Object> edit = task("C edited", "important", true, "urgent", null,
                "dueAt", Instant.now().plus(Duration.ofDays(5)).toString());
        assertThat(call(put("/api/tasks/" + c), edit, 200).get("quadrant").asText()).isEqualTo("SCHEDULE");

        TestUser other = user;
        user = TestUsers.register(mvc);
        call(get("/api/tasks/" + c), null, 404);
        call(delete("/api/tasks/" + c), null, 404);
        user = other;
        call(delete("/api/tasks/" + c), null, 204);
    }
}
