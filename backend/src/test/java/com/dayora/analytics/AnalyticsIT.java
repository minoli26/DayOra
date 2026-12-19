package com.dayora.analytics;

import com.dayora.common.time.AppClock;
import com.dayora.demo.DemoSeeder;
import com.dayora.insight.repository.InsightRepository;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** E23 end to end: the nightly job stores insights and their buttons do what they say. */
class AnalyticsIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private AnalyticsJob job;

    @Autowired
    private DemoSeeder seeder;

    @Autowired
    private InsightRepository insights;

    private TestUser user;
    private LocalDate today;
    private String category;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        today = clock.today();
        category = null;
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (category == null && !c.get("children").isEmpty()) {
                category = c.get("children").get(0).get("id").asText();
            }
        }
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        var res = mvc.perform(user.auth(req)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(expected);
        return res.getContentAsString().isBlank() ? null : TestUsers.read(res.getContentAsString());
    }

    private void spend(int amount, LocalDate day, String merchant) throws Exception {
        Map<String, Object> req = new HashMap<>(Map.of("type", "EXPENSE", "amount", amount, "categoryId", category,
                "occurredAt", clock.startOfDay(day).plusSeconds(9 * 3600).toString()));
        if (merchant != null) {
            req.put("merchant", merchant);
        }
        call(post("/api/transactions"), req, 201);
    }

    private JsonNode insight(String code) throws Exception {
        for (JsonNode i : call(get("/api/insights"), null, 200)) {
            if (code.equals(i.get("ruleCode").asText())) {
                return i;
            }
        }
        return null;
    }

    @Test
    void aSubscriptionBecomesARecurringPaymentWithOneTap() throws Exception {
        LocalDate last = today.minusDays(3);
        for (int m = 2; m >= 0; m--) {
            spend(1500, last.minusMonths(m), "Netflix");
        }
        job.nightly();
        JsonNode i = insight("SUBSCRIPTION");
        assertThat(i.get("actionRuns").asBoolean()).isTrue();
        call(post("/api/insights/" + i.get("id").asText() + "/act"), null, 200);

        JsonNode items = call(get("/api/recurring"), null, 200);
        assertThat(items).hasSize(1);
        assertThat(items.get(0).get("name").asText()).isEqualTo("Netflix");
        assertThat(items.get(0).get("amount").asDouble()).isEqualTo(1500);
        assertThat(LocalDate.parse(items.get(0).get("nextDueDate").asText())).isAfter(last.plusDays(25));
        job.nightly();
        assertThat(insight("SUBSCRIPTION")).isNull();
    }

    @Test
    void aRisingCategoryGetsAWeeklyBudget() throws Exception {
        int[] weeks = {2000, 2500, 3200, 4000};
        for (int w = 0; w < weeks.length; w++) {
            spend(weeks[w], today.minusDays(7L * (weeks.length - w)), null);
        }
        job.nightly();
        JsonNode i = insight("SPENDING_TREND");
        assertThat(i.at("/snapshot/weeks")).hasSize(4);
        assertThat(i.at("/snapshot/weeks/3/amount").asDouble()).isEqualTo(4000);
        call(post("/api/insights/" + i.get("id").asText() + "/act"), null, 200);
        JsonNode budgets = call(get("/api/budgets"), null, 200);
        assertThat(budgets).hasSize(1);
        assertThat(budgets.get(0).get("period").asText()).isEqualTo("WEEKLY");
        assertThat(budgets.get(0).get("amount").asDouble()).isEqualTo(i.at("/snapshot/suggestedBudget").asDouble()).isEqualTo(2600);
    }

    @Test
    void aConfirmedExpenseIsNotQuestionedAgain() throws Exception {
        for (int d = 9; d < 19; d++) {
            spend(300 + d, today.minusDays(d), null);
        }
        spend(4000, today.minusDays(1), null);
        job.nightly();
        JsonNode i = insight("UNUSUAL_EXPENSE");
        assertThat(i.get("title").asText()).startsWith("Is Rs. 4,000 for ");
        call(get("/api/transactions/" + i.at("/snapshot/transactionId").asText()), null, 200);
        call(post("/api/insights/" + i.get("id").asText() + "/act"), null, 200);
        job.nightly();
        assertThat(insight("UNUSUAL_EXPENSE")).isNull();
    }

    @Test
    void theDemoAccountShowsTheDetectors() {
        UUID demo = seeder.reset().userId();
        job.nightly();
        assertThat(insights.findByUserIdAndResolvedAtIsNull(demo)).extracting(x -> x.getRuleCode())
                .contains("SUBSCRIPTION", "UNUSUAL_EXPENSE");
    }
}
