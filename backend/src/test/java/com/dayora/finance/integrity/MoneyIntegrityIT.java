package com.dayora.finance.integrity;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.Parallel;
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
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Final audit: money is recorded exactly once, and every page agrees after a change (F-01 to F-03, F-11, F-13). */
class MoneyIntegrityIT extends AbstractIntegrationTest {

    private static final int CLICKS = 6;
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));

    @Autowired
    JdbcTemplate jdbc;

    private TestUser user;
    private String leaf;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        leaf = call(get("/api/categories"), null, 200).get(0).get("children").get(0).get("id").asText();
    }

    private int perform(MockHttpServletRequestBuilder req, Object body) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mvc.perform(user.auth(req)).andReturn().getResponse().getStatus();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private long transactionCount() {
        return jdbc.queryForObject("select count(*) from transactions where user_id = ?", Long.class, user.id());
    }

    private Map<String, Object> rent(LocalDate due, int amount) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", "Boarding fee");
        m.put("direction", "EXPENSE");
        m.put("amount", amount);
        m.put("categoryId", leaf);
        m.put("frequency", "MONTHLY");
        m.put("dueDay", due.getDayOfMonth());
        m.put("startDate", today.withDayOfMonth(1).toString());
        return m;
    }

    private JsonNode upcoming() throws Exception {
        return call(get("/api/bills/upcoming").param("days", "60"), null, 200).get("upcoming");
    }

    // ---- F-01, F-03, F-11: double clicks and two devices ----

    @Test
    void payingABillSeveralTimesAtOnceRecordsOneExpense() throws Exception {
        call(post("/api/recurring"), rent(today, 12000), 201);
        String bill = upcoming().get(0).get("id").asText();

        List<Integer> statuses = Parallel.run(CLICKS, () -> perform(post("/api/bills/" + bill + "/settle"), null));

        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(409);
        assertThat(transactionCount()).isEqualTo(1);
    }

    @Test
    void buyingAShoppingItemSeveralTimesAtOnceRecordsOneExpense() throws Exception {
        String item = call(post("/api/shopping-items"), Map.of("name", "Rice", "kind", "GROCERY"), 201).get("id").asText();

        List<Integer> statuses = Parallel.run(CLICKS, () -> perform(post("/api/shopping-items/" + item + "/buy"),
                Map.of("price", 450, "recordExpense", true)));

        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(400);
        assertThat(transactionCount()).isEqualTo(1);
    }

    @Test
    void recordingMyShareSeveralTimesAtOnceRecordsOneExpense() throws Exception {
        String group = call(post("/api/groups"), Map.of("name", "Room 4"), 201).get("id").asText();
        String expense = call(post("/api/groups/" + group + "/expenses"),
                Map.of("description", "Gas", "amount", 900, "splitType", "EQUAL"), 201)
                .get("expenses").get(0).get("id").asText();

        List<Integer> statuses = Parallel.run(CLICKS, () -> perform(
                post("/api/groups/" + group + "/expenses/" + expense + "/record-my-share"), Map.of("categoryId", leaf)));

        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(409);
        assertThat(transactionCount()).isEqualTo(1);
    }

    @Test
    void withdrawalsAtTheSameMomentCannotOverdrawAGoal() throws Exception {
        String goal = call(post("/api/goals"), Map.of("name", "Laptop", "targetAmount", 50000,
                "deadline", today.plusMonths(6).toString()), 201).get("id").asText();
        call(post("/api/goals/" + goal + "/contributions"), Map.of("kind", "CONTRIBUTE", "amount", 1000), 201);

        List<Integer> statuses = Parallel.run(CLICKS, () -> perform(post("/api/goals/" + goal + "/contributions"),
                Map.of("kind", "WITHDRAW", "amount", 1000)));

        assertThat(statuses).containsOnlyOnce(201).filteredOn(s -> s != 201).containsOnly(400);
        assertThat(call(get("/api/goals"), null, 200).get(0).get("saved").decimalValue()).isEqualByComparingTo("0");
    }

    // ---- F-02: deleting the expense of a paid bill ----

    @Test
    void deletingTheExpenseOfAPaidBillMakesTheBillUnpaidAgain() throws Exception {
        call(post("/api/recurring"), rent(today, 12000), 201);
        String bill = upcoming().get(0).get("id").asText();
        String tx = call(post("/api/bills/" + bill + "/settle"), Map.of("amount", 12500), 200)
                .get("transactionId").asText();

        call(delete("/api/transactions/" + tx), null, 204);

        JsonNode open = upcoming().get(0);
        assertThat(open.get("id").asText()).isEqualTo(bill);
        assertThat(open.get("displayStatus").asText()).isEqualTo("PENDING");
        assertThat(open.get("amount").decimalValue()).isEqualByComparingTo("12000");
        call(post("/api/bills/" + bill + "/settle"), null, 200);
        assertThat(transactionCount()).isEqualTo(1);
    }

    // ---- F-13: changing a recurring payment ----

    @Test
    void movingTheDueDayAfterPayingDoesNotAskForTheSameMonthAgain() throws Exception {
        String item = call(post("/api/recurring"), rent(today, 12000), 201).get("id").asText();
        call(post("/api/bills/" + upcoming().get(0).get("id").asText() + "/settle"), null, 200);

        // on the last day of a month there is no later day to move to
        LocalDate moved = today.getDayOfMonth() < today.lengthOfMonth() ? today.plusDays(1) : today;
        call(put("/api/recurring/" + item), rent(moved, 13000), 200);

        for (JsonNode b : upcoming()) {
            assertThat(LocalDate.parse(b.get("dueDate").asText()).withDayOfMonth(1))
                    .as("this month is already paid").isAfter(today);
            assertThat(b.get("amount").decimalValue()).isEqualByComparingTo("13000");
        }
        assertThat(upcoming()).isNotEmpty();
    }

    @Test
    void changingTheAmountKeepsMoneyReservedForTheBill() throws Exception {
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", 50000, "incomeType", "ALLOWANCE"), 201);
        String item = call(post("/api/recurring"), rent(today, 12000), 201).get("id").asText();
        String bill = upcoming().get(0).get("id").asText();
        jdbc.update("insert into bill_reservations (user_id, bill_id, amount) values (?, ?, 12000)", user.id(),
                UUID.fromString(bill));

        call(put("/api/recurring/" + item), rent(today, 12500), 200);

        assertThat(upcoming().get(0).get("id").asText()).isEqualTo(bill);
        assertThat(upcoming().get(0).get("amount").decimalValue()).isEqualByComparingTo("12500");
        assertThat(jdbc.queryForObject("select count(*) from bill_reservations where user_id = ?", Long.class,
                user.id())).isEqualTo(1);
    }

    // ---- search ----

    @Test
    void searchFindsNotesWithPercentAndUnderscore() throws Exception {
        for (String note : List.of("Shoes 50% off", "Shoes 500 off", "a_b", "axb", "back\\slash")) {
            call(post("/api/transactions"), Map.of("type", "EXPENSE", "amount", 10, "categoryId", leaf, "note", note),
                    201);
        }
        assertThat(call(get("/api/transactions").param("q", "50%"), null, 200).get("totalItems").asInt()).isEqualTo(1);
        assertThat(call(get("/api/transactions").param("q", "a_b"), null, 200).get("totalItems").asInt()).isEqualTo(1);
        assertThat(call(get("/api/transactions").param("q", "back\\s"), null, 200).get("totalItems").asInt()).isEqualTo(1);
    }
}
