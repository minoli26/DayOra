package com.dayora.common.security;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E29-01 and E29-02: headers, CORS, injection attempts and the login lock. */
class SecurityIT extends AbstractIntegrationTest {

    private int login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password)))).andReturn().getResponse().getStatus();
    }

    @Test
    void answersCarrySecurityHeaders() throws Exception {
        mvc.perform(get("/api/health").secure(true))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000 ; includeSubDomains"))
                .andExpect(header().exists("Permissions-Policy"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("object-src 'none'")));
    }

    @Test
    void onlyKnownOriginsMayCallTheApi() throws Exception {
        mvc.perform(options("/api/me").header("Origin", "http://localhost:3000").header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/api/me").header("Origin", "https://evil.example").header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void sqlAndScriptsAreOnlyText() throws Exception {
        TestUser user = TestUsers.register(mvc);
        String attack = "'; DROP TABLE transactions; -- <script>alert(1)</script>";
        mvc.perform(user.auth(post("/api/transactions")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("type", "INCOME", "amount", 10, "incomeType", "OTHER", "note", attack)))).andExpect(status().isCreated());
        for (String q : new String[]{attack, "' OR '1'='1", "%' OR 1=1 --"}) {
            var res = mvc.perform(user.auth(get("/api/transactions").param("q", q))).andExpect(status().isOk()).andReturn().getResponse();
            JsonNode items = TestUsers.read(res.getContentAsString()).get("items");
            assertThat(items).hasSize(q.equals(attack) ? 1 : 0);
            assertThat(res.getContentType()).startsWith("application/json");
        }
        assertThat(login("x@y.lk' OR '1'='1", "x")).isEqualTo(400);
    }

    @Test
    void fiveWrongPasswordsLockTheLogin() throws Exception {
        TestUser user = TestUsers.register(mvc);
        for (int i = 0; i < 4; i++) {
            assertThat(login(user.email(), "wrong" + i)).isEqualTo(401);
        }
        // a correct password starts the count again
        assertThat(login(user.email(), user.password())).isEqualTo(200);
        for (int i = 0; i < 5; i++) {
            assertThat(login(user.email().toUpperCase(), "wrong" + i)).isEqualTo(401);
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", user.email(), "password", user.password()))))
                .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        // someone else is not affected
        TestUser other = TestUsers.register(mvc);
        assertThat(login(other.email(), other.password())).isEqualTo(200);
    }
}
