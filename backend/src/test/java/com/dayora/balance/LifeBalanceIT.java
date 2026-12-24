package com.dayora.balance;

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
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E26 end to end: no history before the user existed, weights must add up to 100 and change the score. */
class LifeBalanceIT extends AbstractIntegrationTest {

    @org.springframework.beans.factory.annotation.Autowired
    com.dayora.balance.service.BalanceInputs inputs;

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
    void aNewUserHasNoHistoryAndOnlyScoresWhatHasData() throws Exception {
        TestUser user = TestUsers.register(mvc);
        JsonNode o = call(user, get("/api/life-balance"), null, 200);

        assertThat(o.get("history")).isEmpty();
        assertThat(o.get("lastWeek").isNull()).isTrue();
        assertThat(o.at("/weights/financial").asInt()).isEqualTo(25);

        if (LocalDate.now(ZONE).getDayOfWeek() == DayOfWeek.MONDAY) {
            assertThat(o.get("current").isNull()).isTrue();
            return;
        }
        JsonNode dims = o.at("/current/dimensions");
        assertThat(dims.findValuesAsText("dimension")).containsExactly("FINANCIAL", "PRODUCTIVITY", "LEARNING",
                "WELLBEING");
        assertThat(dims.get(0).get("score").isNull()).isTrue();   // no budgets or goals yet
        assertThat(dims.get(3).get("score").isNull()).isFalse();  // sleep and rest come from the calendar
        assertThat(o.at("/current/score").asInt()).isEqualTo(dims.get(3).get("score").asInt());
        assertThat(o.at("/weakest/dimension").asText()).isEqualTo("WELLBEING");
    }

    /** Rent is paid once a month: that week must not look like overspending. */
    @Test
    void aMonthlyBudgetIsJudgedByTheMonth() throws Exception {
        TestUser user = TestUsers.register(mvc);
        String category = call(user, get("/api/categories"), null, 200).get(0).get("children").get(0).get("id").asText();
        call(user, post("/api/budgets"), Map.of("categoryId", category, "period", "MONTHLY", "amount", 30000), 201);
        java.time.ZoneId zone = java.time.ZoneId.of("Asia/Colombo");
        java.time.LocalDate yesterday = java.time.LocalDate.now(zone).minusDays(1);
        call(user, post("/api/transactions"), Map.of("type", "EXPENSE", "amount", 25000, "categoryId", category,
                "occurredAt", yesterday.atTime(9, 0).atZone(zone).toInstant().toString()), 201);
        var week = inputs.week(user.id(), yesterday.with(java.time.temporal.TemporalAdjusters.previousOrSame(
                java.time.DayOfWeek.MONDAY)));
        assertThat(com.dayora.balance.math.BalanceScore.dimensions(week).get(com.dayora.balance.math.Dimension.FINANCIAL)
                .score()).isEqualTo(100);
    }

    @Test
    void weightsMustAddUpTo100() throws Exception {
        TestUser user = TestUsers.register(mvc);
        call(user, put("/api/life-balance/weights"), Map.of("financial", 50, "productivity", 30, "learning", 30,
                "wellbeing", 10), 400);
        call(user, put("/api/life-balance/weights"), Map.of("financial", -10, "productivity", 60, "learning", 30,
                "wellbeing", 20), 400);
        JsonNode o = call(user, put("/api/life-balance/weights"), Map.of("financial", 40, "productivity", 30,
                "learning", 20, "wellbeing", 10), 200);
        assertThat(o.at("/weights/financial").asInt()).isEqualTo(40);
        assertThat(call(user, get("/api/life-balance"), null, 200).at("/weights/wellbeing").asInt()).isEqualTo(10);
    }
}
