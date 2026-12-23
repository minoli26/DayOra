package com.dayora.timemoney;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E25 end to end: busyness from the calendar, no conclusions without enough data, reserve only for heavy weeks. */
class TimeMoneyIT extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(u.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    @Test
    void busynessComesFromTheCalendarAndNothingIsConcludedWithoutData() throws Exception {
        TestUser user = TestUsers.register(mvc);
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        call(user, post("/api/calendar/custom"), Map.of("title", "Hackathon",
                "start", tomorrow.atTime(9, 0).atZone(ZONE).toInstant().toString(),
                "end", tomorrow.atTime(17, 0).atZone(ZONE).toInstant().toString(), "category", "PERSONAL"), 201);
        call(user, post("/api/calendar/custom"), Map.of("title", "Night deploy",
                "start", tomorrow.atTime(22, 0).atZone(ZONE).toInstant().toString(),
                "end", tomorrow.atTime(23, 0).atZone(ZONE).toInstant().toString(), "category", "PERSONAL"), 201);

        JsonNode o = call(user, get("/api/time-money"), null, 200);
        JsonNode day = o.get("nextDays").get(1);
        assertThat(day.get("date").asText()).isEqualTo(tomorrow.toString());
        assertThat(day.at("/load/scheduledMinutes").asInt()).isEqualTo(540);
        assertThat(day.at("/load/lateMinutes").asInt()).isEqualTo(60);
        // S = 9/8 -> 1, L = 1/2 = 0.5: 100 x (0.40 + 0.15 x 0.5) = 47.5 -> 48
        assertThat(day.get("busyness").asInt()).isEqualTo(48);

        assertThat(o.get("model").isNull()).isTrue();
        assertThat(o.get("heavyWeek").isNull()).isTrue();
        assertThat(o.get("correlations")).isEmpty();
        assertThat(o.get("weeks").findValuesAsText("future")).contains("true");

        LocalDate nextMonday = LocalDate.now(ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        call(user, post("/api/time-money/reserve"), Map.of("weekStart", nextMonday.toString()), 400);
    }
}
