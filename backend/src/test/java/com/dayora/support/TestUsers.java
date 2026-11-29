package com.dayora.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Registers throw-away users through the real API and returns their tokens. Used by every *IT. */
public final class TestUsers {

    private static final ObjectMapper JSON = new ObjectMapper();

    private TestUsers() {
    }

    public record TestUser(UUID id, String email, String password, String accessToken, String refreshToken) {

        public MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req) {
            return req.header("Authorization", "Bearer " + accessToken);
        }
    }

    public static TestUser register(MockMvc mvc) throws Exception {
        String email = "user-" + UUID.randomUUID() + "@test.lk";
        String password = "Passw0rd!";
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("name", "Nimal", "email", email,
                                "password", password))))
                .andReturn().getResponse().getContentAsString();
        JsonNode node = JSON.readTree(body);
        return new TestUser(UUID.fromString(node.at("/user/id").asText()), email, password,
                node.get("accessToken").asText(), node.get("refreshToken").asText());
    }

    public static String json(Object value) throws Exception {
        return JSON.writeValueAsString(value);
    }

    public static JsonNode read(String body) throws Exception {
        return JSON.readTree(body);
    }
}
