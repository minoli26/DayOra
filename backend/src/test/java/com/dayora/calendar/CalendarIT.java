package com.dayora.calendar;

import com.dayora.calendar.service.CalendarService;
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

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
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

/** E18-01 .. E18-07 end to end. */
class CalendarIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private CalendarService calendarService;

    private TestUser user;
    private LocalDate monday;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        // always a future week so "free time" is never in the past
        monday = clock.today().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    private JsonNode call(TestUser who, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(who.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        return call(user, req, body, expected);
    }

    private Instant at(LocalDate d, int hour, int minute) {
        return d.atTime(hour, minute).atZone(clock.zone()).toInstant();
    }

    private JsonNode week() throws Exception {
        return call(get("/api/calendar/events").param("from", monday.toString())
                .param("to", monday.plusDays(6).toString()), null, 200);
    }

    private static List<JsonNode> ofType(JsonNode items, String type) {
        List<JsonNode> out = new ArrayList<>();
        items.forEach(i -> {
            if (type.equals(i.get("sourceType").asText())) {
                out.add(i);
            }
        });
        return out;
    }

    private Map<String, Object> event(String title, Instant start, Instant end, String rule) {
        Map<String, Object> m = new HashMap<>(Map.of("title", title, "start", start.toString(), "end", end.toString(),
                "category", "PERSONAL"));
        if (rule != null) {
            m.put("recurrence", rule);
        }
        return m;
    }

    @Test
    void mergesModulesAndFindsConflictsWithAlternatives() throws Exception {
        call(post("/api/meetings"), Map.of("title", "Sprint review", "startsAt", at(monday, 10, 0).toString(),
                "endsAt", at(monday, 11, 0).toString()), 201);
        call(post("/api/calendar/custom"), event("Dentist", at(monday, 10, 30), at(monday, 11, 30), null), 201);
        call(post("/api/calendar/custom"), event("Gym", at(monday, 18, 0), at(monday, 19, 0),
                "FREQ=WEEKLY;BYDAY=MO,WE,FR"), 201);

        JsonNode items = week();
        assertThat(ofType(items, "MEETING")).hasSize(1);
        assertThat(ofType(items, "MEETING").get(0).get("category").asText()).isEqualTo("WORK");
        assertThat(ofType(items, "CUSTOM")).extracting(i -> i.get("title").asText())
                .containsExactly("Dentist", "Gym", "Gym", "Gym");

        // E18-06: the clash is listed and a check for the same block offers three alternatives
        JsonNode clashes = call(get("/api/calendar/conflicts").param("from", monday.toString())
                .param("to", monday.plusDays(6).toString()), null, 200);
        assertThat(clashes).hasSize(1);
        assertThat(clashes.get(0).get("overlapMinutes").asInt()).isEqualTo(30);

        JsonNode check = call(post("/api/calendar/conflicts/check"), Map.of("start", at(monday, 10, 0).toString(),
                "end", at(monday, 11, 0).toString()), 200);
        assertThat(check.get("conflict").asBoolean()).isTrue();
        assertThat(check.get("alternatives")).hasSize(3);
        for (JsonNode alt : check.get("alternatives")) {
            Instant s = Instant.parse(alt.get("start").asText());
            assertThat(s.isBefore(at(monday, 11, 40)) && s.isAfter(at(monday, 8, 50))).isFalse();
        }

        // the nightly scan reports a clash only once
        assertThat(calendarService.reportNewConflicts(user.id(), 30)).isEqualTo(1);
        assertThat(calendarService.reportNewConflicts(user.id(), 30)).isZero();
        assertThat(call(get("/api/notifications"), null, 200).toString()).contains("CALENDAR_CONFLICT");

        // E18-05: free slots never overlap busy time (+10 min buffer)
        JsonNode free = call(get("/api/calendar/free-slots").param("from", monday.toString())
                .param("to", monday.toString()).param("minMinutes", "30"), null, 200);
        assertThat(free).isNotEmpty();
        for (JsonNode f : free) {
            Instant s = Instant.parse(f.get("start").asText());
            Instant e = Instant.parse(f.get("end").asText());
            assertThat(s.isBefore(at(monday, 11, 40)) && e.isAfter(at(monday, 9, 50))).isFalse();
            assertThat(s.isBefore(at(monday, 19, 10)) && e.isAfter(at(monday, 17, 50))).isFalse();
            assertThat(f.get("minutes").asInt()).isGreaterThanOrEqualTo(30);
        }

        call(get("/api/calendar/events").param("from", monday.toString())
                .param("to", monday.plusDays(93).toString()), null, 400);
    }

    @Test
    void dragAndDropThisOrAllOccurrences() throws Exception {
        String id = call(post("/api/calendar/custom"), event("Gym", at(monday, 18, 0), at(monday, 19, 0),
                "FREQ=DAILY;COUNT=5"), 201).get("id").asText();
        String wednesday = "CUSTOM:" + id + "@" + monday.plusDays(2);

        // move only Wednesday to 07:00
        call(post("/api/calendar/move"), Map.of("eventId", wednesday, "originalStart", at(monday.plusDays(2), 18, 0)
                .toString(), "start", at(monday.plusDays(2), 7, 0).toString(), "end",
                at(monday.plusDays(2), 8, 0).toString(), "scope", "THIS"), 200);
        List<JsonNode> gym = ofType(week(), "CUSTOM");
        assertThat(gym).hasSize(5);
        assertThat(gym.stream().filter(g -> Instant.parse(g.get("start").asText()).equals(at(monday.plusDays(2), 7, 0))))
                .hasSize(1);

        // cancel Thursday only
        call(delete("/api/calendar/custom/" + id).param("occurrence", monday.plusDays(3).toString())
                .param("scope", "THIS"), null, 204);
        assertThat(ofType(week(), "CUSTOM")).hasSize(4);

        // move the series one hour later: every occurrence follows and the exceptions are reset
        call(post("/api/calendar/move"), Map.of("eventId", "CUSTOM:" + id + "@" + monday, "originalStart",
                at(monday, 18, 0).toString(), "start", at(monday, 19, 0).toString(), "end",
                at(monday, 20, 30).toString(), "scope", "ALL"), 200);
        gym = ofType(week(), "CUSTOM");
        assertThat(gym).hasSize(5).allSatisfy(g -> {
            var start = Instant.parse(g.get("start").asText()).atZone(clock.zone());
            assertThat(start.getHour()).isEqualTo(19);
            assertThat(Instant.parse(g.get("end").asText())).isEqualTo(start.plusMinutes(90).toInstant());
        });
    }

    @Test
    void fixedCommitmentsNeedConfirmationAndSeriesScope() throws Exception {
        String shiftId = call(post("/api/shifts"), Map.of("title", "Café shift", "days", List.of(1, 3),
                "startTime", "08:00", "endTime", "12:00", "fromDate", monday.minusWeeks(1).toString(),
                "fixed", true), 201).get("id").asText();
        JsonNode shift = ofType(week(), "SHIFT").get(0);
        assertThat(shift.get("fixed").asBoolean()).isTrue();
        assertThat(shift.get("id").asText()).isEqualTo("SHIFT:" + shiftId + "@" + monday);

        Map<String, Object> move = new HashMap<>(Map.of("eventId", shift.get("id").asText(), "originalStart",
                at(monday, 8, 0).toString(), "start", at(monday.plusDays(1), 9, 0).toString(),
                "end", at(monday.plusDays(1), 13, 0).toString(), "scope", "ALL"));
        assertThat(call(post("/api/calendar/move"), move, 409).get("code").asText()).isEqualTo("FIXED_ITEM");
        move.put("confirmFixed", true);
        move.put("scope", "THIS");
        assertThat(call(post("/api/calendar/move"), move, 400).get("code").asText()).isEqualTo("SERIES_ONLY");
        move.put("scope", "ALL");
        call(post("/api/calendar/move"), move, 200);

        // Monday moved to Tuesday 09:00-13:00, Wednesday keeps its day with the new times
        List<JsonNode> shifts = ofType(week(), "SHIFT");
        assertThat(shifts).extracting(s -> Instant.parse(s.get("start").asText()))
                .containsExactly(at(monday.plusDays(1), 9, 0), at(monday.plusDays(2), 9, 0));

        // bills and deadlines can't be dragged
        call(post("/api/calendar/move"), Map.of("eventId", "BILL:" + shiftId, "originalStart",
                at(monday, 0, 0).toString(), "start", at(monday, 9, 0).toString(), "end",
                at(monday, 10, 0).toString()), 404);
    }

    @Test
    void preferencesFilterTheCalendarAndDataIsPrivate() throws Exception {
        call(post("/api/meetings"), Map.of("title", "Standup", "startsAt", at(monday, 9, 0).toString(),
                "endsAt", at(monday, 9, 15).toString()), 201);
        String id = call(post("/api/calendar/custom"), event("Dinner", at(monday, 19, 0), at(monday, 20, 0), null), 201)
                .get("id").asText();

        JsonNode prefs = call(put("/api/calendar/preferences"), Map.of("hiddenTypes", List.of("MEETING"),
                "defaultView", "dayGridMonth"), 200);
        assertThat(prefs.get("defaultView").asText()).isEqualTo("dayGridMonth");
        assertThat(ofType(week(), "MEETING")).isEmpty();
        JsonNode all = call(get("/api/calendar/events").param("from", monday.toString())
                .param("to", monday.plusDays(6).toString()).param("filtered", "false"), null, 200);
        assertThat(ofType(all, "MEETING")).hasSize(1);
        call(put("/api/calendar/preferences"), Map.of("defaultView", "yearly"), 400);

        Map<String, Object> bad = event("Oops", at(monday, 10, 0), at(monday, 9, 0), null);
        call(post("/api/calendar/custom"), bad, 400);
        call(post("/api/calendar/custom"), event("Oops", at(monday, 9, 0), at(monday, 10, 0), "FREQ=HOURLY"), 400);

        TestUser other = TestUsers.register(mvc);
        call(other, get("/api/calendar/custom/" + id), null, 404);
        call(other, delete("/api/calendar/custom/" + id), null, 404);
        JsonNode theirs = call(other, get("/api/calendar/events").param("from", monday.toString())
                .param("to", monday.plusDays(6).toString()), null, 200);
        assertThat(theirs).isEmpty();
        call(delete("/api/calendar/custom/" + id), null, 204);
        assertThat(ofType(week(), "CUSTOM")).isEmpty();
    }
}
