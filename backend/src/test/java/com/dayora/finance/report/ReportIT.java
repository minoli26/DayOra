package com.dayora.finance.report;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E07-01 .. E07-06 end to end. */
class ReportIT extends AbstractIntegrationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Colombo");
    private TestUser user;
    private String lunch;
    private String bus;
    private String food;
    private final LocalDate today = LocalDate.now(ZONE);

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        JsonNode tree = call(get("/api/categories"), null, 200);
        food = tree.get(1).get("id").asText();
        lunch = tree.get(1).get("children").get(1).get("id").asText();
        bus = tree.get(2).get("children").get(0).get("id").asText();
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private void expense(double amount, String category, LocalDate day, int hour, String note) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("type", "EXPENSE");
        m.put("amount", amount);
        m.put("categoryId", category);
        m.put("note", note);
        m.put("occurredAt", day.atTime(hour, 15).atZone(ZONE).toInstant().toString());
        call(post("/api/transactions"), m, 201);
    }

    @Test
    void categoryTrendComparisonHeatmapAndCashflow() throws Exception {
        LocalDate first = today.withDayOfMonth(1);
        expense(600, lunch, first, 13, "lunch, with friends");
        expense(400, bus, first, 8, "=SUM(A1)");
        expense(500, lunch, first.minusMonths(1).plusDays(2), 13, null);
        Map<String, Object> salary = Map.of("type", "INCOME", "amount", 4000, "incomeType", "SALARY",
                "occurredAt", first.atTime(9, 0).atZone(ZONE).toInstant().toString());
        call(post("/api/transactions"), salary, 201);

        JsonNode byCategory = call(get("/api/reports/by-category"), null, 200);
        assertThat(byCategory.get("total").decimalValue()).isEqualByComparingTo("1000");
        assertThat(byCategory.get("slices").get(0).get("name").asText()).isEqualTo("Food");
        assertThat(byCategory.get("slices").get(0).get("percent").decimalValue()).isEqualByComparingTo("60.0");

        call(post("/api/budgets"), Map.of("period", "MONTHLY", "amount", 30000), 201);
        JsonNode trend = call(get("/api/reports/trend").param("from", first.minusMonths(1).toString())
                .param("to", today.toString()).param("granularity", "MONTH"), null, 200);
        assertThat(trend.get("points")).hasSize(2);
        assertThat(trend.get("points").get(1).get("amount").decimalValue()).isEqualByComparingTo("1000");
        assertThat(trend.get("budgetLine").decimalValue()).isEqualByComparingTo("30000");

        JsonNode cmp = call(get("/api/reports/month-comparison").param("month", YearMonth.from(today).toString()),
                null, 200);
        JsonNode foodRow = cmp.get("categories").get(0);
        assertThat(foodRow.get("categoryId").asText()).isEqualTo(food);
        assertThat(foodRow.get("change").decimalValue()).isEqualByComparingTo("100");
        assertThat(foodRow.get("changePercent").decimalValue()).isEqualByComparingTo("20.0");

        JsonNode heat = call(get("/api/reports/heatmap").param("from", first.toString()), null, 200);
        assertThat(heat.get("cells")).hasSize(7 * 24);
        assertThat(heat.get("max").decimalValue()).isEqualByComparingTo("600");
        assertThat(heat.get("busiestSlot").asText()).contains("13:00-14:00");
        JsonNode busOnly = call(get("/api/reports/heatmap").param("from", first.toString())
                .param("categoryId", bus), null, 200);
        assertThat(busOnly.get("max").decimalValue()).isEqualByComparingTo("400");

        JsonNode cash = call(get("/api/reports/income-vs-expense").param("months", "2"), null, 200);
        JsonNode thisMonth = cash.get("months").get(1);
        assertThat(thisMonth.get("income").decimalValue()).isEqualByComparingTo("4000");
        assertThat(thisMonth.get("expense").decimalValue()).isEqualByComparingTo("1000");
        assertThat(thisMonth.get("savingsRate").decimalValue()).isEqualByComparingTo("75.0");

        call(get("/api/reports/month-comparison").param("month", "nope"), null, 400);
    }

    @Test
    void exportsCsvWithFiltersAndPdf() throws Exception {
        LocalDate first = today.withDayOfMonth(1);
        expense(600, lunch, first, 13, "lunch, with friends");
        expense(400, bus, first, 8, "=SUM(A1)");

        MockHttpServletResponse csv = mvc.perform(user.auth(get("/api/reports/export/csv").param("categoryId", food)))
                .andExpect(status().isOk()).andReturn().getResponse();
        String body = csv.getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv.getHeader("Content-Disposition")).contains("attachment").contains(".csv");
        assertThat(body).contains("Date,Type,Amount (LKR)").contains("\"lunch, with friends\"")
                .doesNotContain("Bus");
        String all = mvc.perform(user.auth(get("/api/reports/export/csv"))).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(all).contains("'=SUM(A1)");

        MockHttpServletResponse pdf = mvc.perform(user.auth(get("/api/reports/export/pdf")))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(pdf.getContentType()).isEqualTo("application/pdf");
        assertThat(new String(pdf.getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.getContentAsByteArray().length).isGreaterThan(1500);
    }
}
