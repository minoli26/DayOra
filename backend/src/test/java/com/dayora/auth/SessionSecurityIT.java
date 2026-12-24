package com.dayora.auth;

import com.dayora.auth.service.AuthMailer;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.Parallel;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Final audit: a session ends at once everywhere, and refresh and reset links work once (F-04, F-05, F-08 to F-10). */
class SessionSecurityIT extends AbstractIntegrationTest {

    @MockitoBean
    AuthMailer mailer;
    @MockitoSpyBean
    PasswordEncoder passwords;

    private MockHttpServletResponse send(String path, Object body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json(body))).andReturn()
                .getResponse();
    }

    private TestUser login(TestUser u, String password) throws Exception {
        MockHttpServletResponse res = send("/api/auth/login", Map.of("email", u.email(), "password", password));
        assertThat(res.getStatus()).isEqualTo(200);
        JsonNode n = TestUsers.read(res.getContentAsString());
        return new TestUser(u.id(), u.email(), password, n.get("accessToken").asText(), n.get("refreshToken").asText());
    }

    private int me(TestUser u) throws Exception {
        return mvc.perform(u.auth(get("/api/me"))).andReturn().getResponse().getStatus();
    }

    private String resetLink(TestUser u) throws Exception {
        clearInvocations(mailer);
        assertThat(send("/api/auth/forgot-password", Map.of("email", u.email())).getStatus()).isEqualTo(202);
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendPasswordReset(eq(u.email()), anyString(), token.capture());
        return token.getValue();
    }

    @Test
    void loggingOutEndsTheAccessTokenAtOnceButOnlyOfThatSession() throws Exception {
        TestUser phone = TestUsers.register(mvc);
        TestUser laptop = login(phone, phone.password());

        assertThat(send("/api/auth/logout", Map.of("refreshToken", phone.refreshToken())).getStatus()).isEqualTo(204);

        assertThat(me(phone)).isEqualTo(401);
        assertThat(me(laptop)).isEqualTo(200);
    }

    @Test
    void aRefreshedSessionIsStillTheSameSession() throws Exception {
        TestUser u = TestUsers.register(mvc);
        JsonNode n = TestUsers.read(send("/api/auth/refresh", Map.of("refreshToken", u.refreshToken())).getContentAsString());
        assertThat(send("/api/auth/logout", Map.of("refreshToken", n.get("refreshToken").asText())).getStatus()).isEqualTo(204);
        // the access token from before the refresh belongs to the session that was closed
        assertThat(me(u)).isEqualTo(401);
    }

    @Test
    void changingThePasswordSignsOutOtherDevicesAndKeepsThisOne() throws Exception {
        TestUser phone = TestUsers.register(mvc);
        TestUser laptop = login(phone, phone.password());

        assertThat(mvc.perform(laptop.auth(put("/api/me/password")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("currentPassword", laptop.password(), "newPassword", "Another1!"))))
                .andReturn().getResponse().getStatus()).isEqualTo(204);

        assertThat(me(phone)).isEqualTo(401);
        assertThat(send("/api/auth/refresh", Map.of("refreshToken", phone.refreshToken())).getStatus()).isEqualTo(401);
        assertThat(me(laptop)).isEqualTo(200);
        assertThat(send("/api/auth/refresh", Map.of("refreshToken", laptop.refreshToken())).getStatus()).isEqualTo(200);
    }

    @Test
    void guessingTheCurrentPasswordIsLimited() throws Exception {
        TestUser u = TestUsers.register(mvc);
        int last = 0;
        for (int i = 0; i < 6; i++) {
            last = mvc.perform(u.auth(put("/api/me/password")).contentType(MediaType.APPLICATION_JSON)
                    .content(json(Map.of("currentPassword", "wrong-" + i, "newPassword", "Another1!"))))
                    .andReturn().getResponse().getStatus();
        }
        assertThat(last).isEqualTo(429);
    }

    @Test
    void resettingThePasswordEndsEverySessionAndEveryOtherLink() throws Exception {
        TestUser u = TestUsers.register(mvc);
        String older = resetLink(u);
        String newer = resetLink(u);

        assertThat(send("/api/auth/reset-password", Map.of("token", newer, "newPassword", "NewPassw0rd!")).getStatus())
                .isEqualTo(204);

        assertThat(me(u)).isEqualTo(401);
        assertThat(send("/api/auth/reset-password", Map.of("token", older, "newPassword", "Attack3r!!")).getStatus())
                .isEqualTo(400);
        login(u, "NewPassw0rd!");
    }

    @Test
    void aResetLinkUsedTwiceAtTheSameMomentWorksOnce() throws Exception {
        TestUser u = TestUsers.register(mvc);
        String link = resetLink(u);
        List<Integer> statuses = Parallel.run(4, () -> send("/api/auth/reset-password",
                Map.of("token", link, "newPassword", "NewPassw0rd!")).getStatus());
        assertThat(statuses).containsOnlyOnce(204).filteredOn(s -> s != 204).containsOnly(400);
    }

    @Test
    void onePersonCannotBeFloodedWithResetEmails() throws Exception {
        TestUser u = TestUsers.register(mvc);
        for (int i = 0; i < 12; i++) {
            assertThat(send("/api/auth/forgot-password", Map.of("email", u.email())).getStatus()).isEqualTo(202);
        }
        verify(mailer, atMost(5)).sendPasswordReset(eq(u.email()), anyString(), anyString());
    }

    @Test
    void deletingTheAccountEndsItsAccessToken() throws Exception {
        TestUser u = TestUsers.register(mvc);
        assertThat(mvc.perform(u.auth(post("/api/account/delete")).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("password", u.password())))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(me(u)).isEqualTo(401);
    }

    @Test
    void aRefreshTokenUsedTwiceAtTheSameMomentNeverGivesTwoSessions() throws Exception {
        TestUser u = TestUsers.register(mvc);
        List<Integer> statuses = Parallel.run(4, () -> send("/api/auth/refresh",
                Map.of("refreshToken", u.refreshToken())).getStatus());
        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(401);
    }

    @Test
    void anUnknownEmailTakesAsLongAsAWrongPassword() throws Exception {
        clearInvocations(passwords);
        send("/api/auth/login", Map.of("email", "nobody-" + UUID.randomUUID() + "@test.lk", "password", "wrong-pass"));
        verify(passwords, times(1)).matches(any(), any());
    }

    @Test
    void badRequestsAreNeverServerErrors() throws Exception {
        TestUser u = TestUsers.register(mvc);
        assertThat(mvc.perform(u.auth(post("/api/transactions")).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andReturn().getResponse().getStatus()).isEqualTo(415);
        assertThat(mvc.perform(u.auth(multipart("/api/smart-entry/receipt"))).andReturn().getResponse().getStatus())
                .isEqualTo(400);
        assertThat(mvc.perform(u.auth(get("/api/me")).accept("application/x-unknown")).andReturn().getResponse()
                .getStatus()).isEqualTo(406);

        String email = "twin-" + UUID.randomUUID() + "@test.lk";
        List<Integer> statuses = Parallel.run(5, () -> send("/api/auth/register",
                Map.of("name", "Twin", "email", email, "password", "Passw0rd!")).getStatus());
        assertThat(statuses).containsOnlyOnce(201).filteredOn(s -> s != 201).containsOnly(409);
    }
}
