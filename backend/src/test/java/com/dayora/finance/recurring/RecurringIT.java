package com.dayora.finance.recurring;

import com.dayora.finance.recurring.service.RecurringService;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E04-01 .. E04-05 end to end. */
class RecurringIT extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");

    @Autowired
    RecurringService recurringService;

    private TestUser user;
    private String rent;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        JsonNode boarding = call(get("/api/categories"), null, 200).get(0);
        rent = boarding.get("children").get(0).get("id").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private Map<String, Object> boardingFee(LocalDate due) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", "Boarding fee");
        m.put("direction", "EXPENSE");
        m.put("amount", 12000);
        m.put("categoryId", rent);
        m.put("frequency", "MONTHLY");
        m.put("dueDay", due.getDayOfMonth());
        m.put("startDate", LocalDate.now(ZONE).toString());
        return m;
    }

    @Test
    void recurringPaymentGeneratesBillsThatCanBePaidInOneTap() throws Exception {
        LocalDate due = LocalDate.now(ZONE).plusDays(3);
        JsonNode item = call(post("/api/recurring"), boardingFee(due), 201);
        assertThat(item.get("nextDueDate").asText()).isEqualTo(due.toString());
        assertThat(item.get("reminderOffsets").toString()).isEqualTo("[3,1]");

        JsonNode upcoming = call(get("/api/bills/upcoming").param("days", "30"), null, 200);
        JsonNode bill = upcoming.get("upcoming").get(0);
        assertThat(bill.get("dueDate").asText()).isEqualTo(due.toString());
        assertThat(bill.get("displayStatus").asText()).isEqualTo("PENDING");
        assertThat(upcoming.get("totalToPay").decimalValue()).isGreaterThanOrEqualTo(new java.math.BigDecimal("12000"));

        JsonNode paid = call(post("/api/bills/" + bill.get("id").asText() + "/settle"), Map.of("amount", 12500), 200);
        assertThat(paid.get("displayStatus").asText()).isEqualTo("PAID");
        assertThat(paid.get("transactionId").asText()).isNotBlank();
        assertThat(call(get("/api/wallets"), null, 200).get("totalBalance").decimalValue())
                .isEqualByComparingTo("-12500");

        call(post("/api/bills/" + bill.get("id").asText() + "/settle"), null, 409);
    }

    @Test
    void remindersAreSentThreeDaysBeforeAndOnlyOnce() throws Exception {
        call(post("/api/recurring"), boardingFee(LocalDate.now(ZONE).plusDays(3)), 201);

        recurringService.sendDueReminders();
        recurringService.sendDueReminders();

        JsonNode notifications = call(get("/api/notifications"), null, 200);
        // the insight engine (E21) may add its own advice to keep the money ready, at any moment
        List<JsonNode> reminders = new ArrayList<>();
        notifications.forEach(n -> {
            if (n.get("type").asText().equals("BILL_REMINDER")) {
                reminders.add(n);
            }
        });
        assertThat(reminders).hasSize(1);
        assertThat(reminders.get(0).get("title").asText()).isEqualTo("Boarding fee due in 3 days");
        assertThat(reminders.get(0).get("link").asText()).startsWith("/bills?bill=");
    }

    @Test
    void recurringIncomeGivesNextIncomeDateAndCanBeReceived() throws Exception {
        assertThat(call(get("/api/recurring/next-income"), null, 200).get("source").asText()).isEqualTo("NONE");

        LocalDate payday = LocalDate.now(ZONE).plusDays(5);
        Map<String, Object> salary = new HashMap<>();
        salary.put("name", "Part-time salary");
        salary.put("direction", "INCOME");
        salary.put("amount", 45000);
        salary.put("incomeType", "PART_TIME");
        salary.put("frequency", "MONTHLY");
        salary.put("dueDay", payday.getDayOfMonth());
        salary.put("startDate", LocalDate.now(ZONE).toString());
        call(post("/api/recurring"), salary, 201);

        JsonNode next = call(get("/api/recurring/next-income"), null, 200);
        assertThat(next.get("date").asText()).isEqualTo(payday.toString());
        assertThat(next.get("source").asText()).isEqualTo("RECURRING_INCOME");

        JsonNode bill = call(get("/api/bills/upcoming"), null, 200).get("upcoming").get(0);
        assertThat(bill.get("displayStatus").asText()).isEqualTo("EXPECTED");
        JsonNode received = call(post("/api/bills/" + bill.get("id").asText() + "/settle"), null, 200);
        assertThat(received.get("displayStatus").asText()).isEqualTo("RECEIVED");
        assertThat(call(get("/api/wallets"), null, 200).get("totalBalance").decimalValue())
                .isEqualByComparingTo("45000");
    }

    @Test
    void billsAreAvailableAsCalendarEvents() throws Exception {
        LocalDate due = LocalDate.now(ZONE).plusDays(10);
        call(post("/api/recurring"), boardingFee(due), 201);
        JsonNode events = call(get("/api/bills/calendar").param("from", LocalDate.now(ZONE).toString())
                .param("to", LocalDate.now(ZONE).plusDays(40).toString()), null, 200);
        assertThat(events.get(0).get("start").asText()).isEqualTo(due.toString());
        assertThat(events.get(0).get("title").asText()).isEqualTo("Boarding fee - Rs. 12,000");
        assertThat(events.get(0).get("sourceType").asText()).isEqualTo("BILL");
    }

    @Test
    void expenseItemsNeedALeafCategory() throws Exception {
        Map<String, Object> m = boardingFee(LocalDate.now(ZONE).plusDays(3));
        m.remove("categoryId");
        call(post("/api/recurring"), m, 400);
    }
}
