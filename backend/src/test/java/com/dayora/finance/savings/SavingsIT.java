package com.dayora.finance.savings;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E05-01 .. E05-03 end to end. */
class SavingsIT extends AbstractIntegrationTest {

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

    @Test
    void goalLifecycle() throws Exception {
        String deadline = LocalDate.now(ZoneId.of("Asia/Colombo")).plusMonths(5).toString();
        JsonNode goal = call(post("/api/goals"),
                Map.of("name", "Laptop fund", "targetAmount", 150000, "deadline", deadline), 201);
        String id = goal.get("id").asText();
        assertThat(goal.get("status").asText()).isEqualTo("ON_TRACK");
        int months = goal.get("monthsLeft").asInt();
        assertThat(months).isBetween(5, 6);
        assertThat(goal.get("requiredPerMonth").decimalValue())
                .isEqualByComparingTo(new java.math.BigDecimal(150000).divide(java.math.BigDecimal.valueOf(months),
                        2, java.math.RoundingMode.CEILING));

        call(post("/api/goals"), Map.of("name", "Trip", "targetAmount", 20000, "deadline", deadline), 201);

        JsonNode after = call(post("/api/goals/" + id + "/contributions"),
                Map.of("kind", "CONTRIBUTE", "amount", 60000, "note", "bonus"), 201);
        assertThat(after.get("saved").decimalValue()).isEqualByComparingTo("60000");
        assertThat(after.get("percent").decimalValue()).isEqualByComparingTo("40.0");
        assertThat(after.get("remaining").decimalValue()).isEqualByComparingTo("90000");

        JsonNode err = call(post("/api/goals/" + id + "/contributions"),
                Map.of("kind", "WITHDRAW", "amount", 70000), 400);
        assertThat(err.get("code").asText()).isEqualTo("INSUFFICIENT_SAVINGS");
        call(post("/api/goals/" + id + "/contributions"), Map.of("kind", "WITHDRAW", "amount", 10000), 201);

        JsonNode history = call(get("/api/goals/" + id + "/contributions"), null, 200);
        assertThat(history).hasSize(2);
        assertThat(call(get("/api/goals"), null, 200)).hasSize(2);

        JsonNode done = call(post("/api/goals/" + id + "/contributions"),
                Map.of("kind", "CONTRIBUTE", "amount", 100000), 201);
        assertThat(done.get("status").asText()).isEqualTo("ACHIEVED");
        assertThat(done.get("achievedAt").asText()).isNotBlank();
    }

    @Test
    void deadlineMustBeInTheFuture() throws Exception {
        call(post("/api/goals"), Map.of("name", "Old", "targetAmount", 100,
                "deadline", LocalDate.now(ZoneId.of("Asia/Colombo")).toString()), 400);
    }
}
