package com.dayora;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.dayora.common.time.AppClock;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The three people of the proposal and someone who has just signed up, each through all modules they use. The amounts
 * are worked out by hand in the comments, not with the code under test.
 */
class JourneyIT extends AbstractIntegrationTest {

    @Autowired
    AppClock clock;

    private TestUser user;
    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception {
        user = TestUsers.register(mvc);
        today = clock.today();
    }

    /** Persona 1: an undergraduate in a boarding house with an allowance, fees, lectures, an assignment and an exam. */
    @Test
    void undergraduateInABoardingHouse() throws Exception {
        income(30000, "ALLOWANCE");
        weekly("Allowance", "INCOME", 30000, 10, null);
        weekly("Boarding fee", "EXPENSE", 12000, 5, leaf("Rent", "Boarding", "Housing", "Bills"));
        // (30000 - 12000) / 10 days
        assertThat(perDay()).isEqualTo(1800);

        // 1 an expense changes the wallet, budget, reports, safe-to-spend and Today
        String food = leaf("Food");
        call(post("/api/budgets"), Map.of("categoryId", food, "period", "MONTHLY", "amount", 5000), 201);
        String lunch = expense(500, food);
        assertThat(balance()).isEqualTo(29500);
        assertThat(spentOfBudget()).isEqualTo(500);
        assertThat(monthExpenses()).isEqualTo(500);
        assertThat(perDay()).isEqualTo(1750);
        assertThat(call(get("/api/today"), null, 200).at("/smart/0/value").asText()).isEqualTo("Rs. 1,750 a day");

        // 2 correcting and deleting it recalculates everything again
        call(put("/api/transactions/" + lunch), Map.of("type", "EXPENSE", "amount", 1500, "categoryId", food,
                "occurredAt", clock.now().toString()), 200);
        assertThat(List.of(balance(), spentOfBudget(), monthExpenses(), perDay())).containsExactly(28500.0, 1500.0, 1500.0, 1650.0);
        call(delete("/api/transactions/" + lunch), null, 204);
        assertThat(List.of(balance(), spentOfBudget(), monthExpenses(), perDay())).containsExactly(30000.0, 0.0, 0.0, 1800.0);

        // 3 paying the boarding fee books one expense and marks it in the calendar; what is safe stays the same
        JsonNode bill = call(get("/api/bills/upcoming?days=7"), null, 200).get("upcoming").get(0);
        assertThat(calendar()).contains("Boarding fee");
        call(post("/api/bills/" + bill.get("id").asText() + "/settle"), Map.of(), 200);
        assertThat(balance()).isEqualTo(18000);
        assertThat(perDay()).isEqualTo(1800);
        assertThat(call(get("/api/bills/upcoming?days=7"), null, 200).get("upcoming")).isEmpty();

        // 4 a new assignment is in the planner, the calendar and on Today
        String module = module("IT3010", "Networks");
        String lab = assignment(module, "Routing lab", 3, 3);
        assertThat(calendar()).contains("Routing lab");
        assertThat(call(get("/api/today"), null, 200).toString()).contains("Routing lab");
        assertThat(generatePlan()).contains("Routing lab");
        call(post("/api/exams"), Map.of("moduleId", module, "title", "Networks final", "examAt", at(today.plusDays(20), 9),
                "startsAt", at(today.plusDays(20), 9), "durationMinutes", 120, "type", "FINAL"), 201);

        // 6 the deadline moves: the calendar shows only the new day and no block lies after it
        call(put("/api/assignments/" + lab), Map.of("moduleId", module, "title", "Routing lab", "dueAt", at(today.plusDays(2), 12),
                "weight", 20, "effortHours", 3, "difficulty", 3), 200);
        call(post("/api/planner/replan"), null, 200);
        Instant due = Instant.parse(at(today.plusDays(2), 12));
        JsonNode plan = call(get("/api/planner"), null, 200);
        int blocks = 0;
        for (JsonNode b : plan.get("blocks")) {
            if (lab.equals(b.path("itemId").asText())) {
                blocks++;
                assertThat(Instant.parse(b.get("end").asText())).isBeforeOrEqualTo(due);
            }
        }
        assertThat(blocks).isPositive();

        // 11 deleting it removes it everywhere
        call(delete("/api/assignments/" + lab), null, 204);
        assertThat(calendar()).doesNotContain("Routing lab");
        assertThat(call(get("/api/today"), null, 200).toString()).doesNotContain("Routing lab");
        assertThat(call(get("/api/planner"), null, 200).toString()).doesNotContain("Routing lab");

        // 7 and 8 studying and reviewing cards count
        call(post("/api/study-logs"), Map.of("moduleId", module, "startedAt", Instant.now().minus(Duration.ofHours(1)).toString(),
                "durationMinutes", 50, "focusRating", 4), 201);
        assertThat(call(get("/api/study-stats?weeks=4"), null, 200).get("actualMinutes").asInt()).isEqualTo(50);
        String deck = call(post("/api/decks"), Map.of("name", "Ports", "moduleId", module), 201).get("id").asText();
        String card = call(post("/api/decks/" + deck + "/cards"), Map.of("front", "HTTPS?", "back", "443"), 201).get("id").asText();
        JsonNode reviewed = call(post("/api/flashcards/" + card + "/review"), Map.of("rating", "GOOD"), 200);
        assertThat(reviewed.get("dueDate").asText()).isEqualTo(today.plusDays(1).toString());
        assertThat(call(get("/api/flashcards/due-count"), null, 200).get("due").asInt()).isZero();
        assertScoreInRange();
    }

    /** Persona 2: a student with a part-time job whose shift meets a lecture. */
    @Test
    void studentWithAPartTimeJob() throws Exception {
        income(20000, "PART_TIME");
        LocalDate day = today.plusDays(1);
        String module = module("SE2020", "Architecture");
        call(post("/api/modules/" + module + "/slots"), Map.of("dayOfWeek", day.getDayOfWeek().getValue(),
                "startTime", "09:00", "endTime", "11:00"), 201);
        double before = load(1);

        // 5 the shift is in the calendar, meets the lecture, and makes the day busier
        String shift = call(post("/api/shifts"), Map.of("title", "Cafe shift", "days", List.of(day.getDayOfWeek().getValue()),
                "startTime", "10:00", "endTime", "15:00", "fromDate", today.toString(), "fixed", true), 201).get("id").asText();
        assertThat(calendar()).contains("Cafe shift");
        assertThat(conflicts()).contains("Cafe shift").contains("SE2020");
        assertThat(load(1)).isGreaterThan(before);

        // the study plan keeps clear of both
        assignment(module, "UML report", 4, 4);
        generatePlan();
        Instant from = Instant.parse(at(day, 9));
        Instant to = Instant.parse(at(day, 15));
        for (JsonNode b : call(get("/api/planner"), null, 200).get("blocks")) {
            assertThat(Instant.parse(b.get("end").asText()).isAfter(from) && Instant.parse(b.get("start").asText()).isBefore(to))
                    .as("block during lecture or shift: " + b).isFalse();
        }

        // the shift moves to the afternoon: no conflict any more
        call(put("/api/shifts/" + shift), Map.of("title", "Cafe shift", "days", List.of(day.getDayOfWeek().getValue()),
                "startTime", "13:00", "endTime", "18:00", "fromDate", today.toString(), "fixed", true), 200);
        assertThat(conflicts()).doesNotContain("Cafe shift");

        expense(120, leaf("Transport", "Travel"));
        expense(650, leaf("Food"));
        assertThat(balance()).isEqualTo(19230);
        // one day of spending is no basis for a prediction
        JsonNode tm = call(get("/api/time-money"), null, 200);
        assertThat(tm.get("model").isNull()).isTrue();
        assertThat(tm.get("correlations")).isEmpty();

        call(delete("/api/shifts/" + shift), null, 204);
        assertThat(calendar()).doesNotContain("Cafe shift");
        assertThat(load(1)).isEqualTo(before);
    }

    /** Persona 3: an employee with a salary, bills, a savings goal, a project and weekend classes. */
    @Test
    void employeeFollowingAnExternalDegree() throws Exception {
        income(100000, "SALARY");
        weekly("Salary", "INCOME", 100000, 20, null);
        assertThat(perDay()).isEqualTo(5000);
        String goal = call(post("/api/goals"), Map.of("name", "Laptop", "targetAmount", 200000,
                "deadline", today.plusMonths(8).toString()), 201).get("id").asText();
        call(post("/api/goals/" + goal + "/contributions"), Map.of("kind", "CONTRIBUTE", "amount", 20000), 201);
        // saved money is still in the wallet, but not free: (100000 - 20000) / 20
        assertThat(balance()).isEqualTo(100000);
        assertThat(perDay()).isEqualTo(4000);

        // 9 one purchase, one expense
        String item = call(post("/api/shopping-items"), Map.of("name", "Rice 5 kg", "kind", "GROCERY"), 201).get("id").asText();
        String tx = call(post("/api/shopping-items/" + item + "/buy"), Map.of("price", 2000, "recordExpense", true), 200)
                .get("transactionId").asText();
        call(post("/api/shopping-items/" + item + "/buy"), Map.of("price", 2000, "recordExpense", true), 400);
        assertThat(balance()).isEqualTo(98000);
        assertThat(monthExpenses()).isEqualTo(2000);
        call(delete("/api/transactions/" + tx), null, 204);
        assertThat(balance()).isEqualTo(100000);

        // 10 a preference changes the recommendation: buffer 10000 -> (100000 - 20000 - 10000) / 20
        call(put("/api/safe-to-spend/settings"), Map.of("buffer", 10000, "smoothingFactor", 0.3, "excludedGoals", List.of()), 200);
        assertThat(perDay()).isEqualTo(3500);

        // work: the moved card is still there after reading again, and the meeting is in the calendar
        String project = call(post("/api/projects"), Map.of("name", "Payroll"), 201).get("id").asText();
        String task = call(post("/api/tasks"), Map.of("title", "Import file", "priority", "HIGH", "projectId", project,
                "dueAt", at(today.plusDays(1), 17), "estimateMinutes", 90), 201).get("id").asText();
        call(post("/api/tasks/" + task + "/move"), Map.of("status", "IN_PROGRESS", "index", 0), 200);
        assertThat(call(get("/api/tasks/" + task), null, 200).get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(call(get("/api/today"), null, 200).toString()).contains("Import file");
        call(post("/api/meetings"), Map.of("title", "Sprint review", "projectId", project, "startsAt", at(today.plusDays(1), 10),
                "endsAt", at(today.plusDays(1), 11)), 201);
        assertThat(calendar()).contains("Sprint review");
        call(post("/api/tasks/" + task + "/done"), Map.of("done", true), 200);
        assertThat(call(get("/api/projects"), null, 200).get(0).get("progress").asInt()).isEqualTo(100);

        assertScoreInRange();
        // 12 nothing is readable after signing out
        call(post("/api/auth/logout"), Map.of("refreshToken", user.refreshToken()), 204);
        for (String p : List.of("/api/transactions", "/api/today", "/api/assistant/messages", "/api/me/export")) {
            call(get(p), null, 401);
        }
    }

    /** Someone new: every page answers, nothing is invented. */
    @Test
    void someoneWhoHasJustSignedUp() throws Exception {
        String range = "?from=" + today.minusDays(30) + "&to=" + today;
        for (String p : List.of("/api/today", "/api/transactions", "/api/budgets", "/api/budgets/suggestions", "/api/goals",
                "/api/recurring", "/api/bills/upcoming", "/api/groups", "/api/safe-to-spend", "/api/cash-flow", "/api/insights",
                "/api/reports/by-category" + range, "/api/reports/heatmap" + range, "/api/reports/income-vs-expense",
                "/api/reports/month-comparison", "/api/semesters", "/api/assignments", "/api/exams", "/api/decks", "/api/gpa",
                "/api/progress/modules", "/api/study-stats", "/api/planner", "/api/projects", "/api/tasks", "/api/workload",
                "/api/personal-tasks", "/api/routines/today", "/api/habits", "/api/shopping-items", "/api/lists",
                "/api/calendar/events" + range, "/api/notifications", "/api/time-money", "/api/life-balance")) {
            call(get(p), null, 200);
        }
        assertThat(balance()).isZero();
        JsonNode safe = call(get("/api/safe-to-spend"), null, 200);
        assertThat(safe.get("perDay").asDouble()).isZero();
        assertThat(safe.get("assumed").asBoolean()).isTrue();
        assertThat(call(get("/api/insights"), null, 200).toString()).doesNotContain("CASH_SHORTAGE").doesNotContain("ANOMALY");
        assertThat(call(get("/api/time-money"), null, 200).get("model").isNull()).isTrue();
        String answer = call(post("/api/assistant/chat"), Map.of("message", "How much did I spend this month?"), 200)
                .at("/reply/content").asText();
        assertThat(answer).doesNotContainPattern("[1-9][0-9,]*\\.[0-9]{2}");
    }

    // ---------------------------------------------------------------- helpers

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        var res = mvc.perform(user.auth(req)).andReturn();
        String text = res.getResponse().getContentAsString();
        assertThat(res.getResponse().getStatus()).as(res.getRequest().getRequestURI() + " " + text).isEqualTo(expected);
        return text.isBlank() ? null : TestUsers.read(text);
    }

    private String at(LocalDate day, int hour) {
        return day.atTime(LocalTime.of(hour, 0)).atZone(clock.zone()).toInstant().toString();
    }

    private void income(int amount, String type) throws Exception {
        call(post("/api/transactions"), Map.of("type", "INCOME", "amount", amount, "incomeType", type,
                "occurredAt", clock.now().toString()), 201);
    }

    private String expense(int amount, String category) throws Exception {
        return call(post("/api/transactions"), Map.of("type", "EXPENSE", "amount", amount, "categoryId", category,
                "occurredAt", clock.now().toString()), 201).get("id").asText();
    }

    /** Due once, in the given number of days. */
    private void weekly(String name, String direction, int amount, int inDays, String category) throws Exception {
        LocalDate due = today.plusDays(inDays);
        Map<String, Object> req = new HashMap<>(Map.of("name", name, "direction", direction, "amount", amount,
                "frequency", "WEEKLY", "dueDay", due.getDayOfWeek().getValue(), "startDate", due.toString(), "endDate", due.toString()));
        if (category != null) {
            req.put("categoryId", category);
        }
        call(post("/api/recurring"), req, 201);
    }

    private String leaf(String... parents) throws Exception {
        String any = null;
        for (JsonNode c : call(get("/api/categories"), null, 200)) {
            if (c.get("children").isEmpty()) {
                continue;
            }
            String id = c.get("children").get(0).get("id").asText();
            any = id;
            for (String p : parents) {
                if (c.get("name").asText().contains(p)) {
                    return id;
                }
            }
        }
        return any;
    }

    private String module(String code, String name) throws Exception {
        String sem = call(post("/api/semesters"), Map.of("name", "S1", "startDate", today.minusWeeks(4).toString(),
                "endDate", today.plusWeeks(10).toString()), 201).get("id").asText();
        return call(post("/api/modules"), Map.of("semesterId", sem, "code", code, "name", name, "credits", 3), 201).get("id").asText();
    }

    private String assignment(String module, String title, int inDays, int hours) throws Exception {
        return call(post("/api/assignments"), Map.of("moduleId", module, "title", title, "dueAt", at(today.plusDays(inDays), 20),
                "weight", 20, "effortHours", hours, "difficulty", 3), 201).get("id").asText();
    }

    private String generatePlan() throws Exception {
        call(put("/api/planner/settings"), Map.of("windows", List.of("MORNING", "AFTERNOON", "EVENING", "NIGHT"),
                "maxMinutesPerDay", 240, "blockMinutes", 60, "breakMinutes", 15, "horizonDays", 7,
                "includeWeekends", true, "autoReplan", false), 200);
        return call(post("/api/planner/generate"), null, 200).toString();
    }

    private String calendar() throws Exception {
        return call(get("/api/calendar/events?from=" + today + "&to=" + today.plusDays(8)), null, 200).toString();
    }

    private String conflicts() throws Exception {
        return call(get("/api/calendar/conflicts?from=" + today + "&to=" + today.plusDays(8)), null, 200).toString();
    }

    private double perDay() throws Exception {
        return call(get("/api/safe-to-spend"), null, 200).get("perDay").asDouble();
    }

    private double balance() throws Exception {
        return call(get("/api/wallets"), null, 200).get("totalBalance").asDouble();
    }

    private double spentOfBudget() throws Exception {
        return call(get("/api/budgets"), null, 200).get(0).get("spent").asDouble();
    }

    private double monthExpenses() throws Exception {
        JsonNode rows = call(get("/api/reports/income-vs-expense?months=1"), null, 200);
        return rows.findValue("expense").asDouble();
    }

    private double load(int day) throws Exception {
        JsonNode load = call(get("/api/time-money"), null, 200).at("/nextDays/" + day + "/load");
        return load.get("scheduledMinutes").asDouble() + load.get("shiftMinutes").asDouble();
    }

    private void assertScoreInRange() throws Exception {
        JsonNode score = call(get("/api/life-balance"), null, 200).at("/current/score");
        assertThat(score.isNull() || (score.asInt() >= 0 && score.asInt() <= 100)).as("score " + score).isTrue();
    }
}
