package com.dayora.work.time;

import com.dayora.common.time.AppClock;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.dayora.work.time.service.ScheduleService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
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

/** E16-01 .. E16-05 end to end. */
class WorkTimeIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private ScheduleService scheduleService;

    private TestUser user;
    private LocalDate monday;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        monday = clock.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private Instant at(LocalDate d, int hour) {
        return d.atTime(hour, 0).atZone(clock.zone()).toInstant();
    }

    @Test
    void meetingsShiftsScheduleAndReminders() throws Exception {
        Instant soon = clock.now().plus(Duration.ofMinutes(20));
        Map<String, Object> meeting = new HashMap<>(Map.of("title", "Client check-in", "startsAt", soon.toString(),
                "endsAt", soon.plus(Duration.ofMinutes(30)).toString(), "link", "https://meet.example.com/x",
                "reminderMinutes", 30));
        String mid = call(post("/api/meetings"), meeting, 201).get("id").asText();
        meeting.put("link", "meet.example.com");
        call(post("/api/meetings"), meeting, 400);
        meeting.put("link", "https://meet.example.com/x");
        meeting.put("endsAt", soon.minusSeconds(60).toString());
        call(post("/api/meetings"), meeting, 400);

        // The reminder window (30 min) has started, so the job notifies exactly once.
        assertThat(scheduleService.sendDueReminders()).isGreaterThanOrEqualTo(1);
        assertThat(scheduleService.sendDueReminders()).isZero();
        JsonNode notes = call(get("/api/notifications"), null, 200);
        assertThat(notes.toString()).contains("Meeting: Client check-in").contains("MEETING_REMINDER");

        JsonNode shift = call(post("/api/shifts"), Map.of("title", "Café shift", "days", List.of(6, 7), "startTime", "08:00",
                "endTime", "14:00", "fromDate", monday.minusWeeks(2).toString(), "fixed", true), 201);
        assertThat(shift.get("minutesPerWeek").asLong()).isEqualTo(720);
        assertThat(shift.get("days").toString()).isEqualTo("[6,7]");
        call(post("/api/shifts"), Map.of("title", "Bad", "days", List.of(), "startTime", "08:00", "endTime", "14:00",
                "fromDate", monday.toString(), "fixed", true), 400);
        call(post("/api/shifts"), Map.of("title", "Bad", "days", List.of(1), "startTime", "14:00", "endTime", "08:00",
                "fromDate", monday.toString(), "fixed", true), 400);

        JsonNode items = call(get("/api/work-schedule").param("from", monday.toString())
                .param("to", monday.plusDays(6).toString()), null, 200);
        long shiftItems = 0;
        for (JsonNode i : items) {
            if (i.get("kind").asText().equals("SHIFT")) {
                shiftItems++;
            }
        }
        assertThat(shiftItems).isEqualTo(2);
        call(get("/api/work-schedule").param("from", monday.toString()).param("to", monday.minusDays(1).toString()), null, 400);

        call(delete("/api/meetings/" + mid), null, 204);
        call(delete("/api/shifts/" + shift.get("id").asText()), null, 204);
    }

    @Test
    void timerManualEntriesReportAndWorkload() throws Exception {
        String pid = call(post("/api/projects"), Map.of("name", "Website"), 201).get("id").asText();
        String tid = call(post("/api/tasks"), Map.of("title", "Gallery", "priority", "HIGH", "projectId", pid,
                "estimateMinutes", 120), 201).get("id").asText();

        call(get("/api/time-entries/running"), null, 204);
        JsonNode running = call(post("/api/time-entries/start"), Map.of("taskId", tid), 201);
        assertThat(running.get("running").asBoolean()).isTrue();
        assertThat(running.get("project").get("id").asText()).isEqualTo(pid);
        call(post("/api/time-entries/start"), Map.of("description", "Second"), 409);
        call(get("/api/time-entries/running"), null, 200);
        JsonNode stopped = call(post("/api/time-entries/stop"), null, 200);
        assertThat(stopped.get("running").asBoolean()).isFalse();
        call(post("/api/time-entries/stop"), null, 409);
        call(post("/api/time-entries/start"), Map.of(), 400);

        LocalDate past = clock.today().minusDays(1);
        String eid = call(post("/api/time-entries"), Map.of("taskId", tid, "startedAt", at(past, 9).toString(),
                "endedAt", at(past, 11).plus(Duration.ofMinutes(30)).toString()), 201).get("id").asText();
        call(post("/api/time-entries"), Map.of("description", "Overlap", "startedAt", at(past, 10).toString(),
                "endedAt", at(past, 12).toString()), 409);
        call(post("/api/time-entries"), Map.of("description", "Future", "startedAt", clock.now().plusSeconds(600).toString(),
                "endedAt", clock.now().plusSeconds(4000).toString()), 400);
        call(post("/api/time-entries"), Map.of("description", "Backwards", "startedAt", at(past, 15).toString(),
                "endedAt", at(past, 14).toString()), 400);
        call(post("/api/time-entries"), Map.of("description", "Admin", "startedAt", at(past, 13).toString(),
                "endedAt", at(past, 14).toString()), 201);

        JsonNode report = call(get("/api/time-report").param("from", past.toString()).param("to", clock.today().toString()), null, 200);
        JsonNode gallery = report.get("tasks").get(0);
        assertThat(gallery.get("title").asText()).isEqualTo("Gallery");
        assertThat(gallery.get("estimateMinutes").asInt()).isEqualTo(120);
        assertThat(gallery.get("actualMinutes").asLong()).isBetween(150L, 151L);
        assertThat(gallery.get("variancePercent").asInt()).isBetween(25, 26);
        assertThat(report.get("tasks").get(1).get("title").asText()).isEqualTo("Other work (no task)");
        assertThat(report.get("projects").get(0).get("title").asText()).isEqualTo("Website");

        call(put("/api/time-entries/" + eid), Map.of("taskId", tid, "startedAt", at(past, 9).toString(),
                "endedAt", at(past, 10).toString()), 200);

        JsonNode w = call(get("/api/workload").param("weekStart", past.toString()), null, 200);
        assertThat(w.get("limitHours").asInt()).isEqualTo(60);
        assertThat(w.get("days").size()).isEqualTo(7);
        assertThat(w.get("history").size()).isEqualTo(8);
        assertThat(w.get("categories").get("WORK").asLong()).isGreaterThanOrEqualTo(120);
        assertThat(w.get("overloaded").asBoolean()).isFalse();

        call(put("/api/workload/settings"), Map.of("weeklyLimitHours", 2), 400);
        call(put("/api/workload/settings"), Map.of("weeklyLimitHours", 5), 200);
        // A 6-hour shift on every day of the week pushes the total over 5 hours.
        call(post("/api/shifts"), Map.of("title", "Full week", "days", List.of(1, 2, 3, 4, 5, 6, 7), "startTime", "08:00",
                "endTime", "14:00", "fromDate", monday.minusWeeks(1).toString(), "fixed", true), 201);
        JsonNode over = call(get("/api/workload"), null, 200);
        assertThat(over.get("overloaded").asBoolean()).isTrue();
        assertThat(over.get("percent").asInt()).isGreaterThan(100);

        TestUser owner = user;
        user = TestUsers.register(mvc);
        call(delete("/api/time-entries/" + eid), null, 404);
        call(post("/api/time-entries/start"), Map.of("taskId", tid), 404);
        user = owner;
        call(delete("/api/time-entries/" + eid), null, 204);
    }
}
