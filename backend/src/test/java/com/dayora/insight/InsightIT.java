package com.dayora.insight;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** E21 end to end: domain events create insights, which are ranked, answered, acted on and resolved. */
class InsightIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private RuleEngine engine;

    @Autowired
    private JdbcTemplate jdbc;

    private TestUser user;
    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        today = clock.today();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        var res = mvc.perform(user.auth(req)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(expected);
        return res.getContentAsString().isBlank() ? null : TestUsers.read(res.getContentAsString());
    }

    /** Waits for the background evaluation that an event started. */
    private JsonNode waitFor(String path, int size) throws Exception {
        JsonNode list = null;
        for (int i = 0; i < 60; i++) {
            list = call(get(path), null, 200);
            if (list.size() == size) {
                return list;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Expected " + size + " items but got " + list);
    }

    private String category() throws Exception {
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (!c.get("children").isEmpty()) {
                return c.get("children").get(0).get("id").asText();
            }
        }
        throw new AssertionError("no category");
    }

    private void income(int amount) throws Exception {
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", amount, "incomeType", "SALARY",
                "occurredAt", clock.now().toString()), 201);
    }

    private void task(String title, int days) throws Exception {
        call(post("/api/tasks"), Map.of("title", title, "priority", "HIGH",
                "dueAt", clock.now().plus(days, ChronoUnit.DAYS).toString()), 201);
    }

    private String bill(String name, int amount, int inDays) throws Exception {
        LocalDate due = today.plusDays(inDays);
        call(post("/api/recurring"), Map.of("name", name, "direction", "EXPENSE", "amount", amount,
                "categoryId", category(), "frequency", "WEEKLY", "dueDay", due.getDayOfWeek().getValue(),
                "startDate", due.toString(), "endDate", due.toString()), 201);
        for (JsonNode b : call(get("/api/bills/upcoming?days=30"), null, 200).get("upcoming")) {
            if (b.get("name").asText().equals(name)) {
                return b.get("id").asText();
            }
        }
        throw new AssertionError("bill not found");
    }

    @Test
    void deadlinesCreateOneInsightThatTakesFeedbackAndResolves() throws Exception {
        task("Lab report", 1);
        task("Essay", 3);
        String path = "/api/insights?type=DEADLINE";
        assertThat(call(get(path), null, 200)).isEmpty();
        task("Quiz prep", 5);

        JsonNode i = waitFor(path, 1).get(0);
        String id = i.get("id").asText();
        assertThat(i.get("title").asText()).isEqualTo("3 deadlines in the next 7 days");
        assertThat(i.get("message").asText()).contains("\"Lab report\"");
        assertThat(i.get("reason").asText()).isEqualTo("Due soon: Lab report, Essay, Quiz prep.");
        assertThat(i.at("/snapshot/count").asInt()).isEqualTo(3);
        assertThat(i.get("status").asText()).isEqualTo("NEW");
        // a warning also reaches the notification centre, and the Today page
        assertThat(call(get("/api/notifications"), null, 200).toString()).contains("3 deadlines in the next 7 days");
        assertThat(call(get("/api/today"), null, 200).at("/smart").toString()).contains("3 deadlines", "Why: Due soon");

        // the same situation again: no duplicate, the figures are refreshed
        assertThat(engine.evaluate(user.id(), Trigger.DAILY)).isZero();
        task("Slides", 2);
        for (int n = 0; n < 40 && !call(get(path), null, 200).toString().contains("4 deadlines"); n++) {
            Thread.sleep(250);
        }
        JsonNode list = call(get(path), null, 200);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("title").asText()).startsWith("4 deadlines");

        double before = list.get(0).get("rank").asDouble();
        assertThat(call(post("/api/insights/" + id + "/feedback"), Map.of("useful", false), 200).get("rank").asDouble())
                .isLessThan(before);
        call(post("/api/insights/seen"), null, 204);
        assertThat(call(get(path), null, 200).get(0).get("status").asText()).isEqualTo("SEEN");
        assertThat(call(get("/api/insights?severity=INFO"), null, 200)).isEmpty();

        // dismissed insights stay away, but remain in the history
        call(post("/api/insights/" + id + "/dismiss"), Map.of("dismissed", true), 200);
        engine.evaluate(user.id(), Trigger.DAILY);
        assertThat(call(get(path), null, 200)).isEmpty();
        assertThat(call(get(path + "&history=true"), null, 200)).hasSize(1);

        TestUser owner = user;
        user = TestUsers.register(mvc);
        call(post("/api/insights/" + id + "/dismiss"), Map.of("dismissed", false), 404);
        user = owner;
    }

    @Test
    void lowBalanceBeforeABillOffersToReserveMoney() throws Exception {
        income(5000);
        String billId = bill("Boarding fee", 12000, 4);
        JsonNode i = waitFor("/api/insights?type=PAYMENT", 1).get(0);
        assertThat(i.get("message").asText()).contains("Rs. 7,000 short");
        assertThat(i.get("actionRuns").asBoolean()).isTrue();

        assertThat(call(post("/api/insights/" + i.get("id").asText() + "/act"), null, 200).get("status").asText())
                .isEqualTo("ACTED");
        JsonNode reserved = call(get("/api/bill-reservations"), null, 200);
        assertThat(reserved).hasSize(1);
        assertThat(reserved.get(0).get("reserved").asDouble()).isEqualTo(5000);
        assertThat(call(get("/api/insights?type=PAYMENT"), null, 200)).isEmpty();
        call(post("/api/insights/" + i.get("id").asText() + "/act"), null, 409);

        // everything is reserved now, so a second bill has nothing left
        call(post("/api/bill-reservations/" + bill("Electricity", 2000, 5)), null, 400);
        call(delete("/api/bill-reservations/" + billId), null, 204);
        assertThat(call(get("/api/bill-reservations"), null, 200)).isEmpty();
    }

    @Test
    void enoughMoneyResolvesTheInsight() throws Exception {
        income(1000);
        bill("Internet", 3000, 3);
        waitFor("/api/insights?type=PAYMENT", 1);
        income(10000);
        waitFor("/api/insights?type=PAYMENT", 0);
        assertThat(call(get("/api/insights?type=PAYMENT&history=true"), null, 200).get(0).get("resolved").asBoolean())
                .isTrue();
    }

    @Test
    void budgetRuleRecommendsALimitAndRulesCanBeSwitchedOff() throws Exception {
        String category = category();
        call(post("/api/budgets"), Map.of("categoryId", category, "period", "MONTHLY", "amount", 1000,
                "rollover", false), 201);
        // independent of the date: the rule needs more than one day left, so lower that threshold for the test
        jdbc.update("update insight_rules set params = '{\"minDaysLeft\": 0}' where code = 'BUDGET_OVER'");
        try {
            call(post("/api/transactions"), Map.of("type", "EXPENSE", "amount", 1100, "categoryId", category,
                    "occurredAt", clock.now().toString()), 201);
            JsonNode i = waitFor("/api/insights?type=BUDGET", 1).get(0);
            // the budget alert (E03-03) already told the user
            assertThat(call(get("/api/notifications"), null, 200).findValuesAsText("type"))
                    .contains("BUDGET_ALERT").doesNotContain("INSIGHT");
            assertThat(i.get("title").asText()).contains("Rs. 100 over");
            assertThat(i.get("message").asText()).contains("a day");

            assertThat(call(get("/api/insight-rules"), null, 200).findValuesAsText("code"))
                    .contains("BUDGET_PACE", "BUDGET_OVER", "PAYMENT_RESERVE", "DEADLINE_LOAD");
            call(put("/api/insight-rules/BUDGET_OVER"), Map.of("enabled", false), 200);
            assertThat(call(get("/api/insights?type=BUDGET"), null, 200)).isEmpty();
            assertThat(engine.evaluate(user.id(), Trigger.TRANSACTION)).isZero();
            call(put("/api/insight-rules/NOPE"), Map.of("enabled", false), 404);
        } finally {
            jdbc.update("update insight_rules set params = '{\"minDaysLeft\": 1}' where code = 'BUDGET_OVER'");
        }
    }

    @Test
    void aNewRuleIsJustANewRowAndABrokenOneIsSkipped() throws Exception {
        jdbc.update("""
                insert into insight_rules (code, type, name, description, fact_source, condition, severity,
                title_template, message_template, reason_template)
                values ('T_ONE', 'TEST', 'n', 'd', 'DEADLINES', 'count == 1', 'INFO', 'Only {firstTitle}', 'm', 'r'),
                       ('A_BROKEN', 'TEST', 'n', 'd', 'DEADLINES', 'nothing > 1', 'INFO', 't', 'm', 'r')""");
        try {
            task("Alone", 2);
            assertThat(waitFor("/api/insights?type=TEST", 1).get(0).get("title").asText()).isEqualTo("Only Alone");
        } finally {
            jdbc.update("delete from insight_rules where code in ('T_ONE', 'A_BROKEN')");
        }
    }

    @Test
    void priorityHelperRanksTasksAndBillsTogether() throws Exception {
        income(10000);
        task("Report", 5);
        bill("Boarding fee", 9000, 1);
        JsonNode list = call(get("/api/insights/priorities"), null, 200);
        assertThat(list).hasSize(2);
        assertThat(list.get(0).at("/item/title").asText()).isEqualTo("Boarding fee");
        assertThat(list.get(0).get("reason").asText())
                .isEqualTo("Due tomorrow · Costs Rs. 9,000, 90% of your balance");
        assertThat(list.get(1).get("reason").asText()).isEqualTo("Due in 5 days · High priority");
        call(get("/api/insights/" + UUID.randomUUID() + "/nothing"), null, 404);
    }
}
