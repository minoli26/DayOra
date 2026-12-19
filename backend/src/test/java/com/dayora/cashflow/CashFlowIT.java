package com.dayora.cashflow;

import com.dayora.common.time.AppClock;
import com.dayora.insight.rule.Trigger;
import com.dayora.insight.service.RuleEngine;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** E22 end to end: the amount follows every change, settings count, and a shortage becomes an insight. */
class CashFlowIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private CashFlowService cashFlow;

    @Autowired
    private RuleEngine engine;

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

    private void income(int amount) throws Exception {
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", amount, "incomeType", "SALARY",
                "occurredAt", clock.now().toString()), 201);
    }

    private void recurring(String name, String direction, int amount, int inDays) throws Exception {
        LocalDate due = today.plusDays(inDays);
        Map<String, Object> req = new java.util.HashMap<>(Map.of("name", name, "direction", direction,
                "amount", amount, "frequency", "WEEKLY", "dueDay", due.getDayOfWeek().getValue(),
                "startDate", due.toString(), "endDate", due.toString()));
        if ("EXPENSE".equals(direction)) {
            req.put("categoryId", category);
        }
        call(post("/api/recurring"), req, 201);
    }

    private JsonNode safe() throws Exception {
        return call(get("/api/safe-to-spend"), null, 200);
    }

    @Test
    void theAmountFollowsEveryChange() throws Exception {
        assertThat(safe().get("assumed").asBoolean()).isTrue();
        income(30000);
        recurring("Salary", "INCOME", 50000, 10);
        assertThat(safe().get("perDay").asDouble()).isEqualTo(3000);

        recurring("Boarding fee", "EXPENSE", 12000, 5);
        recurring("After payday", "EXPENSE", 9000, 12);
        JsonNode s = safe();
        assertThat(s.get("fixedPayments").asDouble()).isEqualTo(12000);
        assertThat(s.get("perDay").asDouble()).isEqualTo(1800);
        assertThat(s.get("nextIncomeName").asText()).isEqualTo("Salary");

        call(post("/api/transactions"), Map.of("type", "EXPENSE", "amount", 500, "categoryId", category,
                "occurredAt", clock.now().toString()), 201);
        assertThat(safe().get("perDay").asDouble()).isEqualTo(1750);
        assertThat(safe().get("spentToday").asDouble()).isEqualTo(500);
        assertThat(call(get("/api/today"), null, 200).at("/smart/0/value").asText()).isEqualTo("Rs. 1,750 a day");

        // paying the bill moves money but changes nothing about what is safe
        JsonNode bills = call(get("/api/bills/upcoming?days=7"), null, 200).get("upcoming");
        call(post("/api/bills/" + bills.get(0).get("id").asText() + "/settle"), Map.of(), 200);
        assertThat(safe().get("perDay").asDouble()).isEqualTo(1750);
        assertThat(safe().get("spentToday").asDouble()).isEqualTo(500);
    }

    @Test
    void bufferAndGoalsAreConfigurable() throws Exception {
        income(30000);
        recurring("Salary", "INCOME", 50000, 10);
        String goal = call(post("/api/goals"), Map.of("name", "Laptop", "targetAmount", 100000,
                "deadline", today.plusMonths(6).toString()), 201).get("id").asText();
        call(post("/api/goals/" + goal + "/contributions"), Map.of("kind", "CONTRIBUTE", "amount", 5000), 201);
        assertThat(safe().get("perDay").asDouble()).isEqualTo(2500);

        JsonNode saved = call(put("/api/safe-to-spend/settings"), Map.of("buffer", 2000, "smoothingFactor", 0.5,
                "excludedGoals", List.of()), 200);
        assertThat(saved.at("/goals/0/reserved").asBoolean()).isTrue();
        assertThat(safe().get("perDay").asDouble()).isEqualTo(2300);
        call(put("/api/safe-to-spend/settings"), Map.of("buffer", 2000, "smoothingFactor", 0.5,
                "excludedGoals", List.of(goal)), 200);
        assertThat(safe().get("perDay").asDouble()).isEqualTo(2800);

        call(put("/api/safe-to-spend/settings"), Map.of("buffer", -1, "smoothingFactor", 0.5,
                "excludedGoals", List.of()), 400);
        call(put("/api/safe-to-spend/settings"), Map.of("buffer", 0, "smoothingFactor", 0.5,
                "excludedGoals", List.of(UUID.randomUUID().toString())), 404);
    }

    @Test
    void aShortageBecomesAnInsightWithANewLimit() throws Exception {
        income(13000);
        recurring("Salary", "INCOME", 50000, 10);
        recurring("Boarding fee", "EXPENSE", 12000, 5);
        JsonNode o = call(get("/api/cash-flow"), null, 200);
        assertThat(o.get("actual")).hasSize(15);
        assertThat(o.get("projected")).hasSize(10);
        assertThat(o.at("/bills/0/date").asText()).isEqualTo(today.plusDays(5).toString());
        assertThat(o.at("/forecast/source").asText()).isEqualTo("DEFAULT");
        // Rs. 1,000 for ten days
        assertThat(o.at("/shortage/dailyLimit").asDouble()).isEqualTo(100);

        engine.evaluate(user.id(), Trigger.DAILY);
        JsonNode insights = call(get("/api/insights?type=CASHFLOW"), null, 200);
        assertThat(insights).hasSize(1);
        assertThat(insights.get(0).get("title").asText()).startsWith("You will be Rs.").contains("short on");
        assertThat(insights.get(0).get("message").asText()).contains("Rs. 100 a day");
    }

    @Test
    void expensesBeforeAnyIncomeAreNotAShortage() throws Exception {
        call(post("/api/transactions"), Map.of("type", "EXPENSE", "amount", 1150, "categoryId", category,
                "occurredAt", clock.now().toString()), 201);
        engine.evaluate(user.id(), Trigger.DAILY);
        assertThat(call(get("/api/insights?type=CASHFLOW"), null, 200)).isEmpty();

        // with a bill it is one
        recurring("Boarding fee", "EXPENSE", 12000, 5);
        engine.evaluate(user.id(), Trigger.DAILY);
        assertThat(call(get("/api/insights?type=CASHFLOW"), null, 200)).hasSize(1);
    }

    @Test
    void theCachedValueCanBeStoredInRedis() throws Exception {
        income(13000);
        recurring("Boarding fee", "EXPENSE", 12000, 5);
        try (var out = new ObjectOutputStream(new ByteArrayOutputStream())) {
            out.writeObject(cashFlow.overview(user.id()));
        }
    }
}
