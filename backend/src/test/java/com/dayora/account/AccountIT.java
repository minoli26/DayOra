package com.dayora.account;

import com.dayora.demo.DemoSeeder;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** E29-03 end to end: the export is complete and free of secrets, and a deleted account leaves nothing behind. */
class AccountIT extends AbstractIntegrationTest {

    @Autowired
    private DemoSeeder seeder;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpServletResponse send(TestUser u, MockHttpServletRequestBuilder req, Object body) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mvc.perform(u.auth(req)).andReturn().getResponse();
    }

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        var res = send(u, req, body);
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(expected);
        return res.getContentAsString().isBlank() ? null : TestUsers.read(res.getContentAsString());
    }

    private TestUser demo() throws Exception {
        UUID id = seeder.reset().userId();
        JsonNode s = TestUsers.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", DemoSeeder.EMAIL, "password", DemoSeeder.PASSWORD))))
                .andReturn().getResponse().getContentAsString());
        return new TestUser(id, DemoSeeder.EMAIL, DemoSeeder.PASSWORD, s.get("accessToken").asText(), s.get("refreshToken").asText());
    }

    @Test
    void theExportContainsEverythingButSecrets() throws Exception {
        TestUser user = demo();
        var res = send(user, get("/api/account/export"), null);
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getHeader("Content-Disposition")).matches("attachment; filename=\"dayora-data-.*\\.json\"");
        String body = res.getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = TestUsers.read(body);
        assertThat(data.at("/account/0/email").asText()).isEqualTo(DemoSeeder.EMAIL);
        assertThat(data.get("transactions")).hasSizeGreaterThan(300);
        assertThat(data.has("assignments") && data.has("work_tasks") && data.has("budgets") && data.has("calendar_events")).isTrue();
        assertThat(body).doesNotContain("password", "token_hash", "refresh_tokens", "embedding");

        var zip = send(user, get("/api/account/export?format=CSV"), null);
        String transactions = null;
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip.getContentAsByteArray()))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                if (e.getName().equals("transactions.csv")) {
                    transactions = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        assertThat(transactions).isNotNull().contains("Canteen lunch");
        assertThat(transactions.lines().count()).isEqualTo(data.get("transactions").size() + 1L);
    }

    @Test
    void deletingRemovesEveryRowOfTheUser() throws Exception {
        TestUser user = demo();
        call(user, post("/api/account/delete"), Map.of("password", "wrong"), 400);
        assertThat(rowsOf(user.id())).isNotEmpty();
        call(user, post("/api/account/delete"), Map.of("password", user.password()), 204);
        assertThat(rowsOf(user.id())).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, user.email())).isZero();
        // storage is not running in tests, so the request to delete the files must still be there
        assertThat(jdbc.queryForObject("select count(*) from pending_file_deletions where owner_id = ?", Integer.class, user.id())).isOne();

        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", user.email(), "password", user.password())))).andReturn().getResponse();
        assertThat(login.getStatus()).isEqualTo(401);
        var refresh = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refreshToken", user.refreshToken())))).andReturn().getResponse();
        assertThat(refresh.getStatus()).isEqualTo(401);
    }

    /** Every table with a user_id column that still has rows of this user. */
    private List<String> rowsOf(UUID user) {
        return jdbc.queryForList("""
                select c.table_name from information_schema.columns c
                where c.table_schema = 'public' and c.column_name = 'user_id'""", String.class).stream()
                .filter(t -> jdbc.queryForObject("select count(*) from " + t + " where user_id = ?", Integer.class, user) > 0)
                .toList();
    }

    @Test
    void roommatesKeepTheirBalances() throws Exception {
        TestUser leaving = TestUsers.register(mvc);
        TestUser staying = TestUsers.register(mvc);
        String group = call(leaving, post("/api/groups"), Map.of("name", "Boarding", "inviteEmails", List.of(staying.email())), 201)
                .get("id").asText();
        String invite = call(staying, get("/api/groups/invites"), null, 200).get(0).get("memberId").asText();
        call(staying, post("/api/groups/invites/" + invite + "/accept"), null, 200);
        String category = call(leaving, get("/api/categories"), null, 200).get(0).get("children").get(1).get("id").asText();
        call(leaving, post("/api/groups/" + group + "/expenses"), Map.of("description", "Electricity", "amount", 3000,
                "splitType", "EQUAL", "categoryId", category), 201);

        call(leaving, post("/api/account/delete"), Map.of("password", leaving.password()), 204);
        JsonNode seen = call(staying, get("/api/groups/" + group), null, 200);
        assertThat(seen.get("myBalance").asDouble()).isEqualTo(-1500);
        assertThat(seen.toString()).contains("Deleted user").doesNotContain(leaving.email(), "Nimal\",\"email\":\"user-" + leaving.id());
        assertThat(rowsOf(leaving.id())).isEmpty();
    }

    @Test
    void guessingThePasswordHereIsBlockedToo() throws Exception {
        TestUser user = TestUsers.register(mvc);
        for (int i = 0; i < 5; i++) {
            call(user, post("/api/account/delete"), Map.of("password", "wrong" + i), 400);
        }
        call(user, post("/api/account/delete"), Map.of("password", user.password()), 429);
    }
}
