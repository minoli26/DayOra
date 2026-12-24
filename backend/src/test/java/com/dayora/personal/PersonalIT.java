package com.dayora.personal;

import com.dayora.common.time.AppClock;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.personal.service.PersonalWorkloadSource;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.Parallel;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E17-01 .. E17-05 end to end. */
class PersonalIT extends AbstractIntegrationTest {

    @Autowired
    private AppClock clock;

    @Autowired
    private PersonalTaskService taskService;

    @Autowired
    private PersonalWorkloadSource personalSource;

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
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private static Map<String, Object> todo(String title, Object... kv) {
        Map<String, Object> m = new HashMap<>(Map.of("title", title, "category", "HOME"));
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static int count(JsonNode arr) {
        return arr.size();
    }

    @Test
    void todosViewsStatsAndReminders() throws Exception {
        String bill = call(post("/api/personal-tasks"), todo("Pay water bill", "dueDate", today.toString(),
                "dueTime", LocalTime.now(clock.zone()).plusMinutes(10).withNano(0).toString(), "reminderMinutes", 30), 201).get("id").asText();
        call(post("/api/personal-tasks"), todo("Overdue thing", "dueDate", today.minusDays(3).toString()), 201);
        call(post("/api/personal-tasks"), todo("Later", "dueDate", today.plusDays(20).toString()), 201);
        call(post("/api/personal-tasks"), todo("Someday"), 201);
        call(post("/api/personal-tasks"), todo("Bad", "dueTime", "10:00"), 400);
        call(post("/api/personal-tasks"), todo("Bad", "reminderMinutes", 10), 400);

        JsonNode todayList = call(get("/api/personal-tasks").param("view", "today"), null, 200);
        assertThat(count(todayList)).isEqualTo(2);
        assertThat(todayList.get(0).get("title").asText()).isEqualTo("Overdue thing");
        assertThat(todayList.get(0).get("overdue").asBoolean()).isTrue();
        assertThat(count(call(get("/api/personal-tasks").param("view", "all"), null, 200))).isEqualTo(4);
        call(get("/api/personal-tasks").param("view", "someday"), null, 400);

        // Reminder window (30 min) has begun if the bill is due within 10 minutes - unless it is right after midnight.
        if (LocalTime.now(clock.zone()).isBefore(LocalTime.of(23, 45))) {
            assertThat(taskService.sendDueReminders()).isGreaterThanOrEqualTo(1);
            assertThat(call(get("/api/notifications"), null, 200).toString()).contains("To-do: Pay water bill");
        }

        call(post("/api/personal-tasks/" + bill + "/done"), Map.of("done", true), 200);
        assertThat(count(call(get("/api/personal-tasks").param("view", "done"), null, 200))).isEqualTo(1);
        JsonNode stats = call(get("/api/personal-tasks/stats").param("days", "14"), null, 200);
        assertThat(stats.get("pending").asInt()).isEqualTo(3);
        assertThat(stats.get("overdue").asInt()).isEqualTo(1);
        assertThat(stats.get("doneToday").asInt()).isEqualTo(1);
        assertThat(stats.get("completionRate").asInt()).isEqualTo(25);
        assertThat(stats.get("days").size()).isEqualTo(14);
        assertThat(stats.get("days").get(13).get("added").asInt()).isEqualTo(4);
        call(get("/api/personal-tasks/stats").param("days", "2"), null, 400);
    }

    @Test
    void openingTodaySeveralTimesAtOnceShowsTheRoutineEveryTime() throws Exception {
        call(post("/api/routines"), Map.of("name", "Evening", "timeOfDay", "EVENING",
                "days", List.of(1, 2, 3, 4, 5, 6, 7), "steps", List.of("Read")), 201);

        List<JsonNode> pages = Parallel.run(8, () -> call(get("/api/routines/today"), null, 200));

        assertThat(pages).allSatisfy(page -> assertThat(page).hasSize(1));
        assertThat(pages.stream().map(page -> page.get(0).get("id").asText()).distinct()).hasSize(1);
    }

    @Test
    void routinesHabitsAndWorkload() throws Exception {
        JsonNode r = call(post("/api/routines"), Map.of("name", "Morning", "timeOfDay", "MORNING",
                "days", List.of(1, 2, 3, 4, 5, 6, 7), "steps", List.of("Water", "Stretch"), "durationMinutes", 20), 201);
        call(post("/api/routines"), Map.of("name", "Bad", "timeOfDay", "MORNING", "days", List.of(), "steps", List.of("x")), 400);
        JsonNode inst = call(get("/api/routines/today"), null, 200).get(0);
        assertThat(inst.get("progress").asInt()).isZero();
        String iid = inst.get("id").asText();
        String s1 = inst.get("steps").get(0).get("id").asText();
        String s2 = inst.get("steps").get(1).get("id").asText();
        assertThat(call(post("/api/routine-instances/" + iid + "/steps/" + s1), Map.of("done", true), 200).get("progress").asInt()).isEqualTo(50);
        JsonNode full = call(post("/api/routine-instances/" + iid + "/steps/" + s2), Map.of("done", true), 200);
        assertThat(full.get("done").asBoolean()).isTrue();
        // Renaming a step keeps today's ticks; dropping one removes it.
        call(put("/api/routines/" + r.get("id").asText()), Map.of("name", "Morning", "timeOfDay", "MORNING",
                "days", List.of(1, 2, 3, 4, 5, 6, 7), "steps", List.of("Water (500 ml)", "Stretch", "Plan"), "durationMinutes", 20), 200);
        JsonNode again = call(get("/api/routines/today"), null, 200).get(0);
        assertThat(again.get("steps").get(0).get("title").asText()).isEqualTo("Water (500 ml)");
        assertThat(again.get("steps").get(0).get("done").asBoolean()).isTrue();
        assertThat(again.get("progress").asInt()).isEqualTo(67);
        call(get("/api/routines/today").param("date", today.plusDays(1).toString()), null, 400);

        String hid = call(post("/api/habits"), Map.of("name", "Read", "targetPerWeek", 5), 201).get("id").asText();
        for (int d = 3; d >= 1; d--) {
            call(post("/api/habits/" + hid + "/check"), Map.of("date", today.minusDays(d).toString(), "done", true), 200);
        }
        JsonNode h = call(post("/api/habits/" + hid + "/check"), Map.of("date", today.toString(), "done", true), 200);
        assertThat(h.get("currentStreak").asInt()).isEqualTo(4);
        assertThat(h.get("doneToday").asBoolean()).isTrue();
        h = call(post("/api/habits/" + hid + "/check"), Map.of("date", today.minusDays(2).toString(), "done", false), 200);
        assertThat(h.get("currentStreak").asInt()).isEqualTo(2);
        assertThat(h.get("bestStreak").asInt()).isEqualTo(2);
        call(post("/api/habits/" + hid + "/check"), Map.of("date", today.plusDays(1).toString(), "done", true), 400);
        call(post("/api/habits/" + hid + "/check"), Map.of("date", today.minusDays(30).toString(), "done", true), 400);
        call(post("/api/habits"), Map.of("name", "Bad", "targetPerWeek", 8), 400);

        // Routine time (20 min a day) shows up as personal time in the workload view (E16-05).
        call(post("/api/personal-tasks"), todo("Big clean", "dueDate", today.toString(), "estimateMinutes", 90), 201);
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        assertThat(personalSource.minutes(user.id(), monday, monday.plusDays(6))).isGreaterThanOrEqualTo(110);

        TestUser owner = user;
        user = TestUsers.register(mvc);
        call(post("/api/routine-instances/" + iid + "/steps/" + s1), Map.of("done", false), 404);
        call(post("/api/habits/" + hid + "/check"), Map.of("date", today.toString(), "done", true), 404);
        user = owner;
    }

    @Test
    void shoppingItemBecomesAnExpense() throws Exception {
        String rice = call(post("/api/shopping-items"), Map.of("name", "Rice 5 kg", "quantity", "1", "kind", "GROCERY",
                "estimatedPrice", 1450), 201).get("id").asText();
        String paste = call(post("/api/shopping-items"), Map.of("name", "Toothpaste", "kind", "PERSONAL_CARE"), 201).get("id").asText();
        String pens = call(post("/api/shopping-items"), Map.of("name", "Pens", "kind", "STATIONERY"), 201).get("id").asText();

        call(post("/api/shopping-items/" + rice + "/buy"), Map.of("recordExpense", true), 400);
        JsonNode bought = call(post("/api/shopping-items/" + rice + "/buy"), Map.of("price", 1500, "recordExpense", true), 200);
        assertThat(bought.get("categoryName").asText()).isEqualTo("Groceries");
        String tx = bought.get("transactionId").asText();
        JsonNode t = call(get("/api/transactions/" + tx), null, 200);
        assertThat(t.get("amount").decimalValue()).isEqualByComparingTo("1500");
        assertThat(t.get("type").asText()).isEqualTo("EXPENSE");
        call(post("/api/shopping-items/" + rice + "/buy"), Map.of("price", 1500, "recordExpense", true), 400);

        JsonNode second = call(post("/api/shopping-items/" + paste + "/buy"), Map.of("price", 320, "recordExpense", true), 200);
        assertThat(second.get("categoryName").asText()).isEqualTo("Shopping");
        JsonNode noExpense = call(post("/api/shopping-items/" + pens + "/buy"), Map.of("recordExpense", false), 200);
        assertThat(noExpense.get("transactionId").isNull()).isTrue();

        // Undo deletes the expense.
        JsonNode back = call(post("/api/shopping-items/" + rice + "/unbuy"), null, 200);
        assertThat(back.get("bought").asBoolean()).isFalse();
        call(get("/api/transactions/" + tx), null, 404);

        call(delete("/api/shopping-items/bought"), null, 204);
        JsonNode left = call(get("/api/shopping-items"), null, 200);
        assertThat(left.size()).isEqualTo(1);
        assertThat(left.get(0).get("name").asText()).isEqualTo("Rice 5 kg");
    }

    @Test
    void customListsWithItems() throws Exception {
        JsonNode books = call(post("/api/lists"), Map.of("name", "Books to read", "icon", "book"), 201);
        String id = books.get("id").asText();
        call(post("/api/lists"), Map.of("name", "Bad icon", "icon", "<script>"), 400);

        JsonNode a = call(post("/api/lists/" + id + "/items"), Map.of("text", "Atomic Habits"), 201);
        call(post("/api/lists/" + id + "/items"), Map.of("text", "Deep Work"), 201);
        call(put("/api/lists/" + id + "/items/" + a.get("id").asText()), Map.of("done", true), 200);

        JsonNode all = call(get("/api/lists"), null, 200);
        assertThat(all.size()).isEqualTo(1);
        assertThat(all.get(0).get("itemCount").asLong()).isEqualTo(2);
        assertThat(all.get(0).get("openCount").asLong()).isEqualTo(1);

        JsonNode items = call(get("/api/lists/" + id + "/items"), null, 200);
        assertThat(items.get(0).get("text").asText()).isEqualTo("Deep Work"); // open items first
        assertThat(items.get(1).get("done").asBoolean()).isTrue();

        call(delete("/api/lists/" + id + "/items/done"), null, 204);
        assertThat(call(get("/api/lists/" + id + "/items"), null, 200).size()).isEqualTo(1);

        call(put("/api/lists/" + id), Map.of("name", "Reading list", "icon", "book"), 200);
        assertThat(call(get("/api/lists/" + id), null, 200).get("name").asText()).isEqualTo("Reading list");

        // another user can't see or change it
        TestUser other = TestUsers.register(mvc);
        mvc.perform(other.auth(get("/api/lists/" + id + "/items"))).andExpect(status().isNotFound());

        call(delete("/api/lists/" + id), null, 204);
        assertThat(call(get("/api/lists"), null, 200).size()).isZero();
    }
}
