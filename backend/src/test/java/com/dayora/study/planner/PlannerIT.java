package com.dayora.study.planner;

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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E24 auto study scheduler end to end: plan, accept into sessions, lock, move, automatic re-plan, risk. */
class PlannerIT extends AbstractIntegrationTest {

    private TestUser user;
    private String moduleId;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        LocalDate today = LocalDate.now();
        String sem = call(user, post("/api/semesters"), Map.of("name", "S1", "startDate",
                today.minusWeeks(4).toString(), "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        moduleId = call(user, post("/api/modules"), Map.of("semesterId", sem, "code", "SE2020", "name",
                "Architecture", "credits", 3), 201).get("id").asText();
    }

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(u.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private String assignment(String title, Duration dueIn, int effortHours) throws Exception {
        return call(user, post("/api/assignments"), Map.of("moduleId", moduleId, "title", title, "dueAt",
                Instant.now().plus(dueIn).toString(), "weight", 30, "effortHours", effortHours, "difficulty", 3), 201)
                .get("id").asText();
    }

    private static List<JsonNode> blocks(JsonNode view, String itemId, String status) {
        List<JsonNode> out = new ArrayList<>();
        view.get("blocks").forEach(b -> {
            if ((itemId == null || b.get("itemId").asText().equals(itemId))
                    && (status == null || b.get("status").asText().equals(status))) {
                out.add(b);
            }
        });
        return out;
    }

    @Test
    void proposeAcceptLockMoveAndReplanWhenTheAssignmentIsDone() throws Exception {
        String report = assignment("Design report", Duration.ofDays(4), 4);
        call(user, put("/api/planner/settings"), Map.of("windows", List.of("MORNING", "AFTERNOON", "EVENING"),
                "maxMinutesPerDay", 240, "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7,
                "includeWeekends", true, "autoReplan", true), 200);

        JsonNode view = call(user, post("/api/planner/generate"), null, 200);
        List<JsonNode> proposed = blocks(view, report, "PROPOSED");
        assertThat(proposed).hasSize(4);
        Instant due = Instant.parse(view.at("/items/0/deadline").asText());
        proposed.forEach(b -> assertThat(Instant.parse(b.get("end").asText())).isBeforeOrEqualTo(due));
        assertThat(view.at("/items/0/priority/score").asDouble()).isPositive();
        assertThat(view.at("/items/0/risk/level").asText()).isEqualTo("LOW");

        // E24-04 accept: blocks become study sessions in the calendar
        JsonNode accepted = call(user, post("/api/planner/accept"), Map.of(), 200);
        assertThat(accepted.get("accepted").asInt()).isEqualTo(4);
        LocalDate today = LocalDate.now();
        JsonNode sessions = call(user, get("/api/study-sessions").param("from", today.toString())
                .param("to", today.plusDays(7).toString()), null, 200);
        assertThat(sessions.findValuesAsText("title")).contains("Work on: Design report");

        view = call(user, get("/api/planner"), null, 200);
        List<JsonNode> acc = blocks(view, report, "ACCEPTED");
        assertThat(acc).hasSize(4);
        String keep = acc.getFirst().get("id").asText();
        call(user, put("/api/planner/blocks/" + keep + "/lock").param("locked", "true"), null, 200);

        // moving a block by hand locks it and moves its session
        JsonNode last = acc.getLast();
        Instant newStart = Instant.parse(last.get("start").asText()).plus(Duration.ofMinutes(15));
        JsonNode moved = call(user, put("/api/planner/blocks/" + last.get("id").asText()),
                Map.of("start", newStart.toString()), 200);
        assertThat(moved.get("locked").asBoolean()).isTrue();

        // E24-05 the assignment is submitted: unlocked blocks are dropped automatically, locked ones stay
        call(user, post("/api/assignments/" + report + "/status"), Map.of("status", "SUBMITTED"), 200);
        List<JsonNode> left = List.of();
        for (int i = 0; i < 50; i++) {
            left = blocks(call(user, get("/api/planner"), null, 200), report, "ACCEPTED");
            if (left.size() == 2) {
                break;
            }
            Thread.sleep(200);
        }
        assertThat(left).hasSize(2).allSatisfy(b -> assertThat(b.get("locked").asBoolean()).isTrue());
        JsonNode settings = call(user, get("/api/planner/settings"), null, 200);
        assertThat(settings.get("lastReplanReason").asText()).contains("An assignment changed");

        // other users cannot touch the blocks
        TestUser other = TestUsers.register(mvc);
        call(other, delete("/api/planner/blocks/" + keep), null, 404);
        call(user, delete("/api/planner/blocks/" + keep), null, 204);
    }

    @Test
    void anEventOverAnAcceptedBlockMovesItAndKeepsItInTheCalendar() throws Exception {
        String lab = assignment("Lab sheet", Duration.ofDays(5), 3);
        call(user, put("/api/planner/settings"), Map.of("windows", List.of("MORNING", "AFTERNOON", "EVENING"),
                "maxMinutesPerDay", 240, "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7,
                "includeWeekends", true, "autoReplan", true), 200);
        call(user, post("/api/planner/generate"), null, 200);
        call(user, post("/api/planner/accept"), Map.of(), 200);
        // a new assignment after accepting: its blocks must stay proposed, never accepted behind the user's back
        String essay = assignment("Essay", Duration.ofDays(6), 2);
        JsonNode first = blocks(call(user, get("/api/planner"), null, 200), lab, "ACCEPTED").getFirst();
        Instant start = Instant.parse(first.get("start").asText());

        call(user, post("/api/calendar/custom"), Map.of("title", "Doctor", "start", start.toString(),
                "end", start.plus(Duration.ofMinutes(60)).toString(), "category", "PERSONAL"), 201);
        JsonNode view = null;
        for (int i = 0; i < 50; i++) {
            view = call(user, get("/api/planner"), null, 200);
            boolean gone = blocks(view, lab, "ACCEPTED").stream().noneMatch(b -> b.get("id").equals(first.get("id")));
            if (gone && blocks(view, lab, "ACCEPTED").size() == 3) {
                break;
            }
            Thread.sleep(200);
        }
        List<JsonNode> accepted = blocks(view, lab, "ACCEPTED");
        assertThat(accepted).hasSize(3).noneMatch(b -> b.get("id").equals(first.get("id")))
                .allSatisfy(b -> assertThat(Instant.parse(b.get("start").asText())).isNotEqualTo(start));
        assertThat(blocks(view, essay, "ACCEPTED")).isEmpty();
        assertThat(blocks(view, essay, "PROPOSED")).hasSize(2);
    }

    @Test
    void tooMuchWorkBeforeTheDeadlineIsAtRisk() throws Exception {
        assignment("Final project", Duration.ofHours(30), 40);
        JsonNode view = call(user, get("/api/planner"), null, 200);
        JsonNode item = view.at("/items/0");
        assertThat(item.get("title").asText()).isEqualTo("Final project");
        assertThat(item.at("/risk/level").asText()).isEqualTo("HIGH");
        assertThat(item.at("/risk/extraBlocks").asInt()).isEqualTo(40);

        JsonNode plan = call(user, post("/api/planner/generate"), null, 200);
        assertThat(plan.at("/items/0/unplannedMinutes").asInt()).isPositive();

        call(user, put("/api/planner/settings"), Map.of("windows", List.of(), "maxMinutesPerDay", 10,
                "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7, "includeWeekends", true,
                "autoReplan", true), 400);
        call(user, post("/api/planner/accept"), Map.of("ids", List.of()), 200);
    }

    @Test
    void aBlockAddedByClickingTheWeekIsProposedAndCanBeAccepted() throws Exception {
        String id = assignment("Report", Duration.ofDays(5), 6);
        String start = Instant.now().plus(Duration.ofDays(2)).truncatedTo(ChronoUnit.HOURS).toString();
        JsonNode block = call(user, post("/api/planner/blocks"), Map.of("kind", "ASSIGNMENT", "itemId", id,
                "start", start, "minutes", 90), 201);
        assertThat(block.get("status").asText()).isEqualTo("PROPOSED");
        assertThat(block.get("minutes").asInt()).isEqualTo(90);
        assertThat(block.get("reason").asText()).isEqualTo("Added by you");

        // the same time again, after the deadline, or in the past is refused
        call(user, post("/api/planner/blocks"), Map.of("kind", "ASSIGNMENT", "itemId", id, "start", start), 400);
        call(user, post("/api/planner/blocks"), Map.of("kind", "ASSIGNMENT", "itemId", id,
                "start", Instant.now().plus(Duration.ofDays(6)).toString()), 400);
        call(user, post("/api/planner/blocks"), Map.of("kind", "ASSIGNMENT", "itemId", id,
                "start", Instant.now().minus(Duration.ofHours(1)).toString()), 400);

        JsonNode accepted = call(user, post("/api/planner/accept"), Map.of("ids", List.of(block.get("id").asText())), 200);
        assertThat(accepted.get("accepted").asInt()).isEqualTo(1);
        JsonNode view = call(user, get("/api/planner"), null, 200);
        assertThat(blocks(view, id, "ACCEPTED")).hasSize(1);
    }

    /** Without automatic re-planning too: no block and no study session stays behind. */
    @Test
    void deletingTheAssignmentRemovesItsPlanAndSessions() throws Exception {
        call(user, put("/api/planner/settings"), Map.of("windows", List.of("MORNING", "AFTERNOON", "EVENING", "NIGHT"),
                "maxMinutesPerDay", 180, "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7,
                "includeWeekends", true, "autoReplan", false), 200);
        String gone = assignment("Gone lab", Duration.ofDays(4), 3);
        assignment("Kept lab", Duration.ofDays(5), 2);
        call(user, post("/api/planner/generate"), null, 200);
        call(user, post("/api/planner/accept"), Map.of(), 200);
        String week = "/api/calendar/events?from=" + LocalDate.now() + "&to=" + LocalDate.now().plusDays(8);
        assertThat(call(user, get(week), null, 200).toString()).contains("Work on: Gone lab");

        call(user, delete("/api/assignments/" + gone), null, 204);
        assertThat(call(user, get("/api/planner"), null, 200).toString()).doesNotContain("Gone lab").contains("Kept lab");
        assertThat(call(user, get(week), null, 200).toString()).doesNotContain("Gone lab").contains("Work on: Kept lab");
    }
}
