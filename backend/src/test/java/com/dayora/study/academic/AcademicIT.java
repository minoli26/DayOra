package com.dayora.study.academic;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E09-01 .. E09-04 end to end. */
class AcademicIT extends AbstractIntegrationTest {

    private TestUser user;
    private final LocalDate monday = LocalDate.now(ZoneId.of("Asia/Colombo"))
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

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

    private String semester(String name, LocalDate start, LocalDate end, boolean active) throws Exception {
        return call(post("/api/semesters"), Map.of("name", name, "startDate", start.toString(),
                "endDate", end.toString(), "active", active), 201).get("id").asText();
    }

    @Test
    void onlyOneSemesterIsActiveAndOldOnesCanBeArchived() throws Exception {
        call(get("/api/semesters/active"), null, 204);
        String first = semester("Y1S2", monday.minusWeeks(30), monday.minusWeeks(12), false);
        assertThat(call(get("/api/semesters/active"), null, 200).get("id").asText()).isEqualTo(first);

        String second = semester("Y2S1", monday.minusWeeks(2), monday.plusWeeks(14), true);
        JsonNode list = call(get("/api/semesters"), null, 200);
        assertThat(list).hasSize(2);
        assertThat(list.findValues("active").stream().filter(JsonNode::asBoolean)).hasSize(1);
        assertThat(call(get("/api/semesters/active"), null, 200).get("weekNumber").asInt()).isEqualTo(3);

        JsonNode archived = call(post("/api/semesters/" + first + "/archive"), null, 200);
        assertThat(archived.get("archived").asBoolean()).isTrue();
        assertThat(call(get("/api/semesters/active"), null, 200).get("id").asText()).isEqualTo(second);

        call(post("/api/semesters"), Map.of("name", "Bad", "startDate", monday.toString(),
                "endDate", monday.minusDays(1).toString()), 400);
    }

    @Test
    void modulesTimetableAndDetail() throws Exception {
        String sem = semester("Y2S1", monday.minusWeeks(1), monday.plusWeeks(12), true);
        Map<String, Object> module = new HashMap<>(Map.of("semesterId", sem, "code", "se2020",
                "name", "Software Architecture", "credits", 3, "lecturer", "Dr. Fernando", "color", "#6366f1"));
        String se = call(post("/api/modules"), module, 201).get("id").asText();
        call(post("/api/modules"), module, 409);                       // same code twice
        module.put("code", "IT2030");
        module.put("name", "Data Structures");
        String ds = call(post("/api/modules"), module, 201).get("id").asText();

        call(post("/api/modules/" + se + "/slots"), Map.of("dayOfWeek", 1, "startTime", "08:30",
                "endTime", "10:30", "type", "LECTURE", "venue", "Hall A"), 201);
        JsonNode clash = call(post("/api/modules/" + ds + "/slots"), Map.of("dayOfWeek", 1, "startTime", "10:00",
                "endTime", "12:00"), 409);
        assertThat(clash.get("code").asText()).isEqualTo("TIMETABLE_CLASH");
        String lab = call(post("/api/modules/" + ds + "/slots"), Map.of("dayOfWeek", 3, "startTime", "13:00",
                "endTime", "15:00", "type", "LAB", "link", "https://meet.example.com/x"), 201).get("id").asText();

        JsonNode modules = call(get("/api/modules"), null, 200);
        assertThat(modules).hasSize(2);
        assertThat(modules.get(0).get("code").asText()).isEqualTo("IT2030");
        assertThat(modules.get(1).get("weeklyHours").asDouble()).isEqualTo(2.0);

        // Two weeks of timetable = 2 lectures + 2 labs, all fixed.
        JsonNode classes = call(get("/api/timetable?from=" + monday + "&to=" + monday.plusDays(13)), null, 200);
        assertThat(classes).hasSize(4);
        assertThat(classes.get(0).get("moduleCode").asText()).isEqualTo("SE2020");
        assertThat(classes.get(0).get("fixed").asBoolean()).isTrue();

        call(put("/api/lecture-slots/" + lab), Map.of("dayOfWeek", 4, "startTime", "13:00", "endTime", "16:00",
                "type", "LAB"), 200);
        JsonNode detail = call(get("/api/modules/" + ds), null, 200);
        assertThat(detail.at("/module/name").asText()).isEqualTo("Data Structures");
        assertThat(detail.at("/semester/name").asText()).isEqualTo("Y2S1");
        assertThat(detail.get("slots")).hasSize(1);
        assertThat(detail.at("/slots/0/dayOfWeek").asInt()).isEqualTo(4);
        assertThat(detail.get("summary").isArray()).isTrue();

        call(delete("/api/lecture-slots/" + lab), null, 204);
        call(delete("/api/modules/" + se), null, 204);
        assertThat(call(get("/api/modules"), null, 200)).hasSize(1);
    }

    @Test
    void otherUsersCannotSeeModules() throws Exception {
        String sem = semester("Mine", monday, monday.plusWeeks(10), true);
        String id = call(post("/api/modules"), Map.of("semesterId", sem, "code", "X1", "name", "Secret",
                "credits", 2), 201).get("id").asText();
        user = TestUsers.register(mvc);
        call(get("/api/modules/" + id), null, 404);
        call(post("/api/modules"), Map.of("semesterId", sem, "code", "X2", "name", "Hack", "credits", 2), 404);
    }
}
