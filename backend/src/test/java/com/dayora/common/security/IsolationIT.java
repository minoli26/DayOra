package com.dayora.common.security;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.dayora.demo.DemoSeeder;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * E29-01 user isolation over the whole API. User A owns the demo data; user B calls every endpoint of the application
 * with A's ids. New endpoints are found automatically: one with an id this test does not know makes it fail.
 */
class IsolationIT extends AbstractIntegrationTest {

    private record Endpoint(String method, String path, HandlerMethod handler) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    /** First part of the path to the table its {id} belongs to. */
    private static final Map<String, String> TABLES = new HashMap<>(Map.ofEntries(
            Map.entry("alarms", "alarms"), Map.entry("assignment-subtasks", "assignment_subtasks"),
            Map.entry("assignments", "assignments"), Map.entry("assistant", "assistant_actions"),
            Map.entry("bills", "bill_instances"), Map.entry("bill-reservations", "bill_instances"),
            Map.entry("budgets", "budgets"), Map.entry("calendar", "calendar_events"),
            Map.entry("categories", "categories"), Map.entry("decks", "flashcard_decks"),
            Map.entry("exam-topics", "exam_topics"), Map.entry("exams", "exams"), Map.entry("favourites", "favourites"),
            Map.entry("flashcards", "flashcards"), Map.entry("goals", "savings_goals"),
            Map.entry("groups", "expense_groups"), Map.entry("habits", "habits"), Map.entry("insights", "insights"),
            Map.entry("lecture-slots", "lecture_slots"), Map.entry("lists", "personal_lists"),
            Map.entry("materials", "lecture_materials"), Map.entry("meetings", "meetings"),
            Map.entry("modules", "study_modules"), Map.entry("notifications", "notifications"),
            Map.entry("personal-tasks", "personal_tasks"), Map.entry("planner", "study_plan_blocks"),
            Map.entry("projects", "projects"), Map.entry("quiz-answers", "quiz_answers"),
            Map.entry("quiz-attempts", "quiz_attempts"), Map.entry("quizzes", "quizzes"),
            Map.entry("recurring", "recurring_items"), Map.entry("reminders", "reminders"),
            Map.entry("routine-instances", "routine_instances"), Map.entry("routines", "routines"),
            Map.entry("semesters", "semesters"), Map.entry("shifts", "work_shifts"),
            Map.entry("shopping-items", "shopping_items"), Map.entry("study-logs", "study_logs"),
            Map.entry("study-sessions", "study_sessions"), Map.entry("tasks", "work_tasks"),
            Map.entry("time-entries", "time_entries"), Map.entry("transactions", "transactions"),
            Map.entry("wallets", "wallets")));
    /** Second ids in a path, and ids that are not called {id}. */
    private static final Map<String, String> NAMED = Map.of("stepId", "routine_steps", "itemId", "personal_list_items",
            "expenseId", "shared_expenses", "memberId", "group_members", "transactionId", "transactions");

    /** Known differences: the path has no id of a user. */
    private static final List<String> NOT_AN_ID = List.of("/api/insight-rules/{code}");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;
    @Autowired
    DemoSeeder seeder;
    @Autowired
    JdbcTemplate jdbc;

    private List<Endpoint> endpoints() {
        List<Endpoint> out = new ArrayList<>();
        mapping.getHandlerMethods().forEach((info, m) -> info.getPathPatternsCondition().getPatterns().forEach(p ->
                info.getMethodsCondition().getMethods().forEach(v -> {
                    if (p.getPatternString().startsWith("/api/")) {
                        out.add(new Endpoint(v.name(), p.getPatternString(), m));
                    }
                })));
        out.sort(java.util.Comparator.comparing(Endpoint::toString));
        return out;
    }

    @Test
    void everyEndpointNeedsALogin() throws Exception {
        List<String> open = new ArrayList<>();
        for (Endpoint e : endpoints()) {
            if (e.path().startsWith("/api/auth/") || e.path().equals("/api/health")) {
                continue;
            }
            String path = VARIABLE.matcher(e.path()).replaceAll(UUID.randomUUID().toString());
            int status = mvc.perform(request(HttpMethod.valueOf(e.method()), path).contentType(MediaType.APPLICATION_JSON)
                    .content("{}")).andReturn().getResponse().getStatus();
            if (status != 401) {
                open.add(e + " -> " + status);
            }
        }
        assertThat(open).isEmpty();
    }

    @Test
    void anotherUserReachesNothing() throws Exception {
        UUID a = seeder.reset().userId();
        addWhatTheDemoLacks(a);
        TestUser b = TestUsers.register(mvc);
        Map<String, String> before = settled(a);

        List<String> wrong = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        List<String> onlyInvalid = new ArrayList<>();
        int called = 0;
        for (Endpoint e : endpoints()) {
            if (!e.path().contains("{") || NOT_AN_ID.contains(e.path())) {
                continue;
            }
            String path = fill(e.path(), a);
            if (path == null) {
                unknown.add(e.toString());
                continue;
            }
            MockHttpServletRequestBuilder req = e.path().endsWith("/file-upload") ? multipart(path)
                    : request(HttpMethod.valueOf(e.method()), path);
            var res = mvc.perform(b.auth(req).contentType(MediaType.APPLICATION_JSON).content(json(IsolationBodies.of(e.handler())))
                    .param("weekStart", LocalDate.now().toString())
                    .param("locked", "true")).andReturn().getResponse();
            called++;
            if (res.getStatus() == 400) {
                onlyInvalid.add(e + " -> " + res.getContentAsString());
            } else if (res.getStatus() != 404 && res.getStatus() != 403) {
                wrong.add(e + " -> " + res.getStatus() + " " + res.getContentAsString());
            }
        }
        int total = called;
        assertAll(() -> assertThat(unknown).as("endpoints without test data").isEmpty(),
                () -> assertThat(wrong).as("B got something else than 'not found'").isEmpty(),
                () -> assertThat(onlyInvalid).as("stopped by validation, so ownership was not tested").isEmpty(),
                () -> assertThat(total).isGreaterThan(130),
                () -> assertThat(fingerprint(a)).as("A's data").isEqualTo(before));
    }

    @Test
    void listsOfAnotherUserShowNothingOfMine() throws Exception {
        UUID a = seeder.reset().userId();
        addWhatTheDemoLacks(a);
        TestUser b = TestUsers.register(mvc);
        List<String> ids = new ArrayList<>(List.of(a.toString()));
        for (String t : ownedTables()) {
            if (hasId(t)) {
                ids.addAll(jdbc.queryForList("select id::text from " + t + " where user_id = ? limit 200", String.class, a));
            }
        }
        assertThat(ids).hasSizeGreaterThan(1000);
        String today = LocalDate.now().toString();
        Map<String, String> plain = Map.of("from", LocalDate.now().minusMonths(2).toString(), "to", today,
                "month", today.substring(0, 7), "weekStart", today, "q", "a");
        // the same filters with ids of A: an answer may repeat the id it was asked for, but show nothing else of A
        Map<String, String> filters = Map.of("moduleId", one("study_modules", a), "semesterId", one("semesters", a),
                "walletId", one("wallets", a), "categoryId", one("categories", a), "projectId", one("projects", a));
        List<String> leaks = new ArrayList<>();
        int answered = 0;
        for (Endpoint e : endpoints()) {
            if (!e.method().equals("GET") || e.path().contains("{") || e.path().startsWith("/api/admin")) {
                continue;
            }
            for (boolean filtered : new boolean[]{false, true}) {
                MockHttpServletRequestBuilder req = b.auth(get(e.path()));
                plain.forEach(req::param);
                if (filtered) {
                    filters.forEach(req::param);
                }
                var res = mvc.perform(req).andReturn().getResponse();
                String body = res.getContentAsString();
                answered += !filtered && res.getStatus() == 200 ? 1 : 0;
                ids.stream().filter(id -> !filtered || !filters.containsValue(id)).filter(body::contains).findFirst()
                        .ifPresent(id -> leaks.add(e + " shows " + id));
            }
        }
        assertThat(leaks).isEmpty();
        assertThat(answered).isGreaterThan(60);
    }

    /** B may not link own new records to A's categories, modules, projects and so on. */
    @Test
    void idsOfAnotherUserInTheBodyAreRefused() throws Exception {
        UUID a = seeder.reset().userId();
        addWhatTheDemoLacks(a);
        TestUser b = TestUsers.register(mvc);
        String now = java.time.Instant.now().toString();
        String later = java.time.Instant.now().plusSeconds(3600).toString();
        String nextMonth = LocalDate.now().plusMonths(1).toString();
        String category = jdbc.queryForObject("select id::text from categories where user_id = ? and parent_id is not null limit 1", String.class, a);
        String module = one("study_modules", a);
        Map<String, Map<String, Object>> bodies = new LinkedHashMap<>();
        bodies.put("/api/transactions#category", Map.of("type", "EXPENSE", "amount", 5, "categoryId", category));
        bodies.put("/api/transactions#wallet", Map.of("type", "INCOME", "amount", 5, "incomeType", "OTHER", "walletId", one("wallets", a)));
        bodies.put("/api/budgets", Map.of("categoryId", category, "period", "MONTHLY", "amount", 100));
        bodies.put("/api/categories", Map.of("name", "Mine", "parentId", one("categories", a)));
        bodies.put("/api/recurring", Map.of("name", "Rent", "kind", "EXPENSE", "direction", "EXPENSE", "amount", 5, "frequency", "MONTHLY",
                "dueDay", 5, "startDate", nextMonth, "categoryId", category));
        bodies.put("/api/modules", Map.of("semesterId", one("semesters", a), "code", "X1", "name", "X", "credits", 3));
        bodies.put("/api/assignments", Map.of("moduleId", module, "title", "X", "dueAt", later));
        bodies.put("/api/exams", Map.of("moduleId", module, "title", "X", "examAt", later, "startsAt", later, "type", "FINAL", "durationMinutes", 60));
        bodies.put("/api/decks", Map.of("moduleId", module, "name", "X"));
        bodies.put("/api/study-sessions", Map.of("moduleId", module, "title", "X", "plannedStart", later, "plannedMinutes", 60, "goal", "x"));
        bodies.put("/api/study-logs", Map.of("moduleId", module, "startedAt", now, "durationMinutes", 30, "source", "MANUAL"));
        bodies.put("/api/tasks", Map.of("projectId", one("projects", a), "title", "X", "priority", "LOW"));
        bodies.put("/api/meetings", Map.of("projectId", one("projects", a), "title", "X", "startsAt", now, "endsAt", later));
        bodies.put("/api/time-entries", Map.of("taskId", one("work_tasks", a), "startedAt", now, "endedAt", later, "minutes", 30));
        bodies.put("/api/quizzes", Map.of("moduleId", module, "count", 5));
        bodies.put("/api/notes/ask", Map.of("moduleId", module, "question", "What is a key?"));
        bodies.put("/api/notes/search", Map.of("moduleId", module, "query", "key"));
        List<String> accepted = new ArrayList<>();
        for (var e : bodies.entrySet()) {
            var res = mvc.perform(b.auth(request(HttpMethod.POST, e.getKey().split("#")[0]))
                    .contentType(MediaType.APPLICATION_JSON).content(json(e.getValue()))).andReturn().getResponse();
            String text = res.getContentAsString();
            if (res.getStatus() < 400 || text.contains("VALIDATION_FAILED") || res.getStatus() >= 500) {
                accepted.add(e.getKey() + " -> " + res.getStatus() + " " + text);
            }
        }
        assertThat(accepted).isEmpty();
    }

    // ---------------------------------------------------------------- helpers

    private String fill(String pattern, UUID owner) {
        String table = TABLES.get(pattern.split("/")[2]);
        Matcher m = VARIABLE.matcher(pattern);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String t = NAMED.getOrDefault(m.group(1), table);
            if (t == null) {
                return null;
            }
            String id = one(t, owner);
            if (id == null) {
                return null;
            }
            m.appendReplacement(out, id);
        }
        return m.appendTail(out).toString();
    }

    private String one(String table, UUID owner) {
        String owned = switch (table) {
            case "expense_groups" -> "created_by = ?";
            case "shared_expenses" -> "paid_by = ?";
            case "routine_steps" -> "routine_id in (select id from routines where user_id = ?)";
            case "personal_list_items" -> "list_id in (select id from personal_lists where user_id = ?)";
            default -> "user_id = ?";
        };
        List<String> r = jdbc.queryForList("select id::text from " + table + " where " + owned + " limit 1", String.class, owner);
        return r.isEmpty() ? null : r.get(0);
    }

    private List<String> ownedTables() {
        return jdbc.queryForList("""
                select table_name from information_schema.columns where table_schema = 'public' and column_name = 'user_id'
                order by 1""", String.class);
    }

    private boolean hasId(String table) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from information_schema.columns where table_schema = 'public' and table_name = ?
                               and column_name = 'id')""", Boolean.class, table));
    }

    /** A hash of every row of the user, per table. Tables written by jobs in the background are left out. */
    private Map<String, String> fingerprint(UUID owner) {
        Map<String, String> out = new TreeMap<>();
        for (String t : ownedTables()) {
            if (List.of("insights", "notifications", "material_indexes", "document_chunks", "calendar_conflict_alerts",
                    "budget_alerts", "ai_usage", "refresh_tokens", "life_balance_scores").contains(t)) {
                continue;
            }
            out.put(t, jdbc.queryForObject("select count(*) || ':' || coalesce(md5(string_agg(x::text, '|' order by x::text)), '') from "
                    + t + " x where user_id = ?", String.class, owner));
        }
        return out;
    }

    /** The planner re-plans in the background after the seed: wait until nothing changes any more. */
    private Map<String, String> settled(UUID owner) throws InterruptedException {
        Map<String, String> last = fingerprint(owner);
        for (int same = 0, i = 0; same < 4 && i < 60; i++) {
            Thread.sleep(1000);
            Map<String, String> now = fingerprint(owner);
            same = now.equals(last) ? same + 1 : 0;
            last = now;
        }
        return last;
    }

    private void addWhatTheDemoLacks(UUID a) {
        IsolationBodies.addMissing(jdbc, a);
    }
}
