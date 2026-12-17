package com.dayora.finance.budget;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E03-01 .. E03-05 end to end. */
class BudgetIT extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private TestUser user;
    private String food;
    private String lunch;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        for (JsonNode p : call(get("/api/categories"), null, 200)) {
            if (p.get("name").asText().equals("Food")) {
                food = p.get("id").asText();
                lunch = p.get("children").get(1).get("id").asText();
            }
        }
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private void spend(double amount, Instant at) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("type", "EXPENSE");
        m.put("amount", amount);
        m.put("categoryId", lunch);
        if (at != null) {
            m.put("occurredAt", at.toString());
        }
        call(post("/api/transactions"), m, 201);
    }

    @Test
    void onlyOneActiveBudgetPerCategoryAndPeriod() throws Exception {
        call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 9000), 201);
        JsonNode err = call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 5000),
                409);
        assertThat(err.get("code").asText()).isEqualTo("BUDGET_EXISTS");
        call(post("/api/budgets"), Map.of("categoryId", food, "period", "WEEKLY", "amount", 2000), 201);
        call(post("/api/budgets"), Map.of("period", "MONTHLY", "amount", 30000), 201);
    }

    @Test
    void progressIncludesSubCategoriesAndAlertsFireOncePerThreshold() throws Exception {
        String id = call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 1000), 201)
                .get("id").asText();

        spend(500, null);   // 50 %
        spend(100, null);   // 60 % - no new alert
        spend(250, null);   // 85 % -> 80 % alert
        spend(300, null);   // 115 % -> 100 % alert

        JsonNode budget = call(get("/api/budgets"), null, 200).get(0);
        assertThat(budget.get("id").asText()).isEqualTo(id);
        assertThat(budget.get("spent").decimalValue()).isEqualByComparingTo("1150");
        assertThat(budget.get("remaining").decimalValue()).isEqualByComparingTo("-150");
        assertThat(budget.get("status").asText()).isEqualTo("OVER");
        assertThat(budget.get("alertsSent").toString()).isEqualTo("[50,80,100]");

        JsonNode notifications = call(get("/api/notifications"), null, 200);
        assertThat(notifications).hasSize(3);
        assertThat(notifications.get(0).get("title").asText()).isEqualTo("Food budget exceeded");
        assertThat(notifications.get(0).get("severity").asText()).isEqualTo("CRITICAL");
        assertThat(call(get("/api/notifications/unread-count"), null, 200).get("count").asInt()).isEqualTo(3);

        spend(10, null);
        assertThat(call(get("/api/notifications"), null, 200)).hasSize(3);
        call(post("/api/notifications/read-all"), null, 204);
        assertThat(call(get("/api/notifications/unread-count"), null, 200).get("count").asInt()).isZero();
    }

    @Test
    void budgetCreatedAfterSpendingAlertsImmediately() throws Exception {
        spend(900, null);
        call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 1000), 201);

        JsonNode notifications = call(get("/api/notifications"), null, 200);
        assertThat(notifications).hasSize(2);
        assertThat(call(get("/api/budgets"), null, 200).get(0).get("alertsSent").toString()).isEqualTo("[50,80]");
    }

    @Test
    void rolloverCarriesLastMonthsUnusedBudget() throws Exception {
        LocalDate lastMonth = LocalDate.now(ZONE).withDayOfMonth(1).minusMonths(1).plusDays(4);
        spend(600, lastMonth.atTime(12, 0).atZone(ZONE).toInstant());
        call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 1000,
                "rollover", true), 201);

        JsonNode budget = call(get("/api/budgets"), null, 200).get(0);
        assertThat(budget.get("carriedOver").decimalValue()).isEqualByComparingTo("400");
        assertThat(budget.get("available").decimalValue()).isEqualByComparingTo("1400");

        call(patch("/api/budgets/" + budget.get("id").asText()), Map.of("rollover", false), 200);
        assertThat(call(get("/api/budgets"), null, 200).get(0).get("available").decimalValue())
                .isEqualByComparingTo("1000");
    }

    @Test
    void suggestionsUseTheLastThreeMonths() throws Exception {
        LocalDate first = LocalDate.now(ZONE).withDayOfMonth(1);
        spend(8000, first.minusMonths(3).plusDays(2).atTime(12, 0).atZone(ZONE).toInstant());
        spend(8500, first.minusMonths(2).plusDays(2).atTime(12, 0).atZone(ZONE).toInstant());
        spend(9000, first.minusMonths(1).plusDays(2).atTime(12, 0).atZone(ZONE).toInstant());

        JsonNode suggestions = call(get("/api/budgets/suggestions"), null, 200);
        assertThat(suggestions.get(0).get("categoryName").asText()).isEqualTo("Overall");
        JsonNode foodSuggestion = suggestions.get(1);
        assertThat(foodSuggestion.get("categoryName").asText()).isEqualTo("Food");
        assertThat(foodSuggestion.get("suggestedMonthly").decimalValue()).isEqualByComparingTo("9000");
        assertThat(foodSuggestion.get("explanation").asText()).contains("Average of the last 3 months");
    }
}
