package com.dayora.auth;

import com.dayora.auth.service.AuthMailer;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E01-01 .. E01-08 end to end against a real PostgreSQL. */
class AuthIT extends AbstractIntegrationTest {

    @MockitoBean
    AuthMailer mailer;

    @Test
    void registerReturnsTokensAndProfileDefaultsToLkr() throws Exception {
        TestUser u = TestUsers.register(mvc);

        mvc.perform(u.auth(get("/api/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(u.email()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.profile.currency").value("LKR"))
                .andExpect(jsonPath("$.profile.onboardingCompleted").value(false));
    }

    @Test
    void duplicateEmailAndWeakPasswordAreRejected() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "X", "email", u.email().toUpperCase(), "password", "Passw0rd!"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "X", "email", "new@test.lk", "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
    }

    @Test
    void wrongCredentialsGiveGenericError() throws Exception {
        TestUser u = TestUsers.register(mvc);
        for (var body : new Map[]{Map.of("email", u.email(), "password", "wrong-pass"),
                Map.of("email", "nobody@test.lk", "password", "wrong-pass")}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(body)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", u.email(), "password", u.password()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void refreshRotatesTokenAndLogoutRevokesIt() throws Exception {
        TestUser u = TestUsers.register(mvc);
        String body = mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", u.refreshToken()))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String rotated = TestUsers.read(body).get("refreshToken").asText();

        // the old token cannot be reused
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", u.refreshToken()))))
                .andExpect(status().isUnauthorized());
        // reuse detection revoked the rotated one as well
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", rotated))))
                .andExpect(status().isUnauthorized());

        TestUser v = TestUsers.register(mvc);
        mvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", v.refreshToken()))))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", v.refreshToken()))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordResetLinkWorksOnlyOnce() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", u.email()))))
                .andExpect(status().isAccepted());
        // unknown emails get the same answer
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "ghost@test.lk"))))
                .andExpect(status().isAccepted());

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(mailer).sendPasswordReset(eq(u.email()), anyString(), token.capture());

        var reset = Map.of("token", token.getValue(), "newPassword", "NewPassw0rd!");
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(json(reset)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(json(reset)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", u.email(), "password", "NewPassw0rd!"))))
                .andExpect(status().isOk());
    }

    @Test
    void onboardingAndProfileEditing() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(u.auth(put("/api/me/onboarding")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("userType", "BOTH", "incomeType", "ALLOWANCE", "paydayDay", 25,
                                "sleepStart", "23:00", "sleepEnd", "06:30", "preferredStudyTime", "EVENING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.profile.currency").value("LKR"))
                .andExpect(jsonPath("$.profile.paydayDay").value(25))
                .andExpect(jsonPath("$.profile.areas.length()").value(4));

        mvc.perform(u.auth(put("/api/me/profile")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("theme", "DARK", "name", "Nimal P"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.theme").value("DARK"))
                .andExpect(jsonPath("$.name").value("Nimal P"));

        // choose which areas show in the app; an empty choice is rejected
        mvc.perform(u.auth(put("/api/me/profile")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("areas", List.of("WORK", "MONEY")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.areas.length()").value(2))
                .andExpect(jsonPath("$.profile.areas[0]").value("WORK"))
                .andExpect(jsonPath("$.profile.areas[1]").value("MONEY"));
        mvc.perform(u.auth(put("/api/me/profile")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("areas", List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onboardingPicksAreasFromUserType() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(u.auth(put("/api/me/onboarding")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("userType", "WORKER", "incomeType", "SALARY"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.areas.length()").value(3))
                .andExpect(jsonPath("$.profile.areas[0]").value("WORK"));
    }

    @Test
    void changePasswordRequiresCurrentPassword() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(u.auth(put("/api/me/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "nope-nope", "newPassword", "Another1!"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        mvc.perform(u.auth(put("/api/me/password")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", u.password(), "newPassword", "Another1!"))))
                .andExpect(status().isNoContent());
    }

    @Test
    void adminEndpointsAreForbiddenForUsersAndTokensAreRequired() throws Exception {
        TestUser u = TestUsers.register(mvc);
        mvc.perform(u.auth(get("/api/admin/users"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", "Bearer forged.token.value"))
                .andExpect(status().isUnauthorized());
    }
}
