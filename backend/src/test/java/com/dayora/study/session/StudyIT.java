package com.dayora.study.session;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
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

/** E11-01 .. E11-04 end to end. */
class StudyIT extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private TestUser user;
    private String moduleId;
    private final LocalDate today = LocalDate.now(ZONE);

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate", today.minusWeeks(4).toString(),
                "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        moduleId = call(post("/api/modules"), Map.of("semesterId", sem, "code", "IT2030", "name", "DSA",
                "credits", 4), 201).get("id").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    @Test
    void planLogAndStatistics() throws Exception {
        Instant tomorrow7pm = today.plusDays(1).atTime(19, 0).atZone(ZONE).toInstant();
        JsonNode session = call(post("/api/study-sessions"), Map.of("moduleId", moduleId,
                "plannedStart", tomorrow7pm.toString(), "plannedMinutes", 90), 201);
        assertThat(session.get("title").asText()).isEqualTo("Study IT2030");
        assertThat(session.get("status").asText()).isEqualTo("PLANNED");

        Instant earlier = Instant.now().minus(Duration.ofHours(2));
        JsonNode planned = call(post("/api/study-sessions"), Map.of("moduleId", moduleId, "title", "Trees",
                "plannedStart", earlier.toString(), "plannedMinutes", 60), 201);
        // Pomodoro finished: 2 x 25 minutes logged against the planned session.
        Map<String, Object> log = new HashMap<>(Map.of("moduleId", moduleId, "sessionId", planned.get("id").asText(),
                "startedAt", earlier.toString(), "durationMinutes", 50, "source", "TIMER", "pomodoros", 2,
                "focusRating", 4));
        String logId = call(post("/api/study-logs"), log, 201).get("id").asText();
        call(post("/api/study-logs"), Map.of("moduleId", moduleId, "startedAt", Instant.now().minus(Duration.ofDays(1))
                .toString(), "durationMinutes", 40, "focusRating", 2), 201);
        call(post("/api/study-logs"), Map.of("moduleId", moduleId, "startedAt", Instant.now().plus(Duration.ofDays(1))
                .toString(), "durationMinutes", 40), 400);

        JsonNode sessions = call(get("/api/study-sessions?from=" + today.minusDays(1) + "&to=" + today.plusDays(2)),
                null, 200);
        assertThat(sessions.findValuesAsText("status")).contains("DONE", "PLANNED");

        JsonNode stats = call(get("/api/study-stats?weeks=4"), null, 200);
        assertThat(stats.get("actualMinutes").asLong()).isEqualTo(90);
        // 60 from today; the 90-minute session counts too unless tomorrow is already next week.
        assertThat(stats.get("plannedMinutes").asLong()).isIn(60L, 150L);
        assertThat(stats.get("pomodoros").asInt()).isEqualTo(2);
        assertThat(stats.get("averageFocus").asDouble()).isEqualTo(3.0);
        assertThat(stats.get("streakDays").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(stats.get("weeks")).hasSize(4);
        assertThat(stats.at("/modules/0/module/code").asText()).isEqualTo("IT2030");

        log.put("durationMinutes", 75);
        log.put("focusRating", 5);
        assertThat(call(put("/api/study-logs/" + logId), log, 200).get("durationMinutes").asInt()).isEqualTo(75);
        call(delete("/api/study-logs/" + logId), null, 204);
        assertThat(call(get("/api/study-logs?moduleId=" + moduleId), null, 200)).hasSize(1);

        JsonNode detail = call(get("/api/modules/" + moduleId), null, 200);
        assertThat(detail.get("summary").findValuesAsText("label")).contains("Studied this week");
    }

    @Test
    void sessionsCannotOverlapFixedLectures() throws Exception {
        LocalDate nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        call(post("/api/modules/" + moduleId + "/slots"), Map.of("dayOfWeek", 1, "startTime", "09:00",
                "endTime", "11:00"), 201);
        JsonNode err = call(post("/api/study-sessions"), Map.of("moduleId", moduleId,
                "plannedStart", nextMonday.atTime(10, 0).atZone(ZONE).toInstant().toString(), "plannedMinutes", 60), 409);
        assertThat(err.get("code").asText()).isEqualTo("CLASHES_WITH_CLASS");
        call(post("/api/study-sessions"), Map.of("moduleId", moduleId,
                "plannedStart", nextMonday.atTime(11, 0).atZone(ZONE).toInstant().toString(), "plannedMinutes", 60), 201);
    }
}
