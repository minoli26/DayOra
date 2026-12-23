package com.dayora.sprint4;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * E30-01 one flow across the Sprint 4 features: an assignment is planned by the study planner (E24), the accepted
 * blocks make tomorrow busier (E25), the assistant sees the deadline (E27) and the Today page shows the plan.
 */
class Sprint4FlowIT extends AbstractIntegrationTest {

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(u.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    @Test
    void anAssignmentFlowsThroughPlannerBusynessAssistantAndToday() throws Exception {
        TestUser user = TestUsers.register(mvc);
        LocalDate today = LocalDate.now();
        String sem = call(user, post("/api/semesters"), Map.of("name", "S1", "startDate",
                today.minusWeeks(4).toString(), "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        String module = call(user, post("/api/modules"), Map.of("semesterId", sem, "code", "IT3010", "name",
                "Networks", "credits", 3), 201).get("id").asText();
        call(user, post("/api/assignments"), Map.of("moduleId", module, "title", "Routing lab", "dueAt",
                Instant.now().plus(Duration.ofDays(3)).toString(), "weight", 20, "effortHours", 3, "difficulty", 3), 201);

        double busyBefore = call(user, get("/api/time-money"), null, 200).at("/nextDays/1/load/scheduledMinutes").asDouble();

        call(user, put("/api/planner/settings"), Map.of("windows", List.of("MORNING", "AFTERNOON", "EVENING", "NIGHT"),
                "maxMinutesPerDay", 180, "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7,
                "includeWeekends", true, "autoReplan", false), 200);
        JsonNode plan = call(user, post("/api/planner/generate"), null, 200);
        assertThat(plan.get("blocks")).hasSize(3);
        assertThat(call(user, post("/api/planner/accept"), Map.of(), 200).get("accepted").asInt()).isEqualTo(3);

        // accepted blocks are study sessions in the calendar, so the coming days are busier
        JsonNode tm = call(user, get("/api/time-money"), null, 200);
        double planned = 0;
        for (int i = 0; i < 4; i++) {
            planned += tm.at("/nextDays/" + i + "/load/scheduledMinutes").asDouble();
        }
        assertThat(planned).isGreaterThanOrEqualTo(180 + busyBefore);

        JsonNode due = call(user, post("/api/assistant/chat"), Map.of("message", "What is due this week?"), 200);
        assertThat(due.at("/reply/content").asText()).contains("Routing lab");

        JsonNode todayPage = call(user, get("/api/today"), null, 200);
        assertThat(todayPage.toString()).contains("study-plan");
    }
}
