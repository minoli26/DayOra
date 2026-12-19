package com.dayora.today;

import com.dayora.common.time.AppClock;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** E20-01 .. E20-04 end to end. */
class TodayIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    private TestUser user;
    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        today = clock.today();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        var res = mvc.perform(user.auth(req)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(expected);
        return res.getContentAsString().isBlank() ? null : TestUsers.read(res.getContentAsString());
    }

    private JsonNode today() throws Exception {
        return call(get("/api/today"), null, 200);
    }

    private void complete(String itemId, boolean done, int expected) throws Exception {
        call(post("/api/today/complete"), Map.of("itemId", itemId, "done", done), expected);
    }

    private void pin(String itemId, boolean pinned, int expected) throws Exception {
        call(post("/api/today/pins"), Map.of("itemId", itemId, "pinned", pinned), expected);
    }

    private static List<String> titles(JsonNode list) {
        List<String> out = new ArrayList<>();
        list.forEach(n -> out.add(n.at("/item/title").asText()));
        return out;
    }

    private String workTask(String title, String priority, int dueInDays) throws Exception {
        return "WORK_TASK:" + call(post("/api/tasks"), Map.of("title", title, "priority", priority,
                "dueAt", clock.now().plus(dueInDays, ChronoUnit.DAYS).toString()), 201).get("id").asText();
    }

    @Test
    void timelineIsInTimeOrderAndItemsCanBeTickedOff() throws Exception {
        call(post("/api/personal-tasks"), Map.of("title", "Late call", "category", "HOME",
                "dueDate", today.toString(), "dueTime", "21:00"), 201);
        String early = "PERSONAL_TASK:" + call(post("/api/personal-tasks"), Map.of("title", "Early walk",
                "category", "HEALTH", "dueDate", today.toString(), "dueTime", "06:00"), 201).get("id").asText();
        call(post("/api/routines"), Map.of("name", "Morning", "timeOfDay", "MORNING",
                "days", List.of(1, 2, 3, 4, 5, 6, 7), "steps", List.of("Water", "Stretch")), 201);
        call(post("/api/personal-tasks"), Map.of("title", "Tomorrow", "category", "HOME",
                "dueDate", today.plusDays(1).toString()), 201);

        JsonNode timeline = today().get("timeline");
        assertThat(titles(timeline)).containsExactly("Early walk", "Morning", "Late call");
        assertThat(timeline.get(1).get("completable").asBoolean()).isTrue();

        complete(early, true, 204);
        complete(timeline.get(1).at("/item/id").asText(), true, 204);
        JsonNode after = today().get("timeline");
        assertThat(titles(after)).containsExactly("Morning", "Late call");
        assertThat(after.get(0).get("done").asBoolean()).isTrue();

        complete("nonsense", true, 400);
        complete("SHIFT:" + UUID.randomUUID(), true, 400);
        user = TestUsers.register(mvc);
        complete(early, false, 404);
    }

    @Test
    void prioritiesComeFromDeadlineAndPriorityAndCanBePinned() throws Exception {
        workTask("Urgent tomorrow", "URGENT", 1);
        workTask("High in 3 days", "HIGH", 3);
        workTask("Medium in 5 days", "MEDIUM", 5);
        String low = workTask("Low in 10 days", "LOW", 10);

        JsonNode top = today().get("priorities");
        assertThat(titles(top)).containsExactly("Urgent tomorrow", "High in 3 days", "Medium in 5 days");
        assertThat(top.get(0).get("reason").asText()).isEqualTo("Due tomorrow · Urgent priority");

        pin(low, true, 204);
        top = today().get("priorities");
        assertThat(titles(top)).containsExactly("Low in 10 days", "Urgent tomorrow", "High in 3 days");
        assertThat(top.get(0).get("pinned").asBoolean()).isTrue();

        pin(low, false, 204);
        assertThat(titles(today().get("priorities"))).doesNotContain("Low in 10 days");
        pin("WORK_TASK:" + UUID.randomUUID(), true, 404);
    }

    @Test
    void nextSevenDaysMixesPaymentsAndDeadlines() throws Exception {
        workTask("Report", "HIGH", 2);
        workTask("Far away", "HIGH", 20);
        JsonNode leaf = null;
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (leaf == null && !c.get("children").isEmpty()) {
                leaf = c.get("children").get(0);
            }
        }
        LocalDate due = today.plusDays(3);
        call(post("/api/recurring"), Map.of("name", "Boarding fee", "direction", "EXPENSE", "amount", 12000,
                "categoryId", leaf.get("id").asText(), "frequency", "WEEKLY",
                "dueDay", due.getDayOfWeek().getValue(), "startDate", due.toString(), "endDate", due.toString()), 201);

        JsonNode upcoming = today().get("upcoming");
        assertThat(titles(upcoming.get("items"))).containsExactly("Report", "Boarding fee");
        assertThat(upcoming.get("totalToPay").asDouble()).isEqualTo(12000);

        // an area that is switched off disappears
        call(put("/api/me/profile"), Map.of("areas", List.of("MONEY")), 200);
        assertThat(titles(today().at("/upcoming/items"))).containsExactly("Boarding fee");
    }
}
