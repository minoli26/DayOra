package com.dayora.assistant;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E27 without an API key: built-in answers with the same tools, and nothing is written before Confirm. */
class AssistantIT extends AbstractIntegrationTest {

    private JsonNode call(TestUser u, MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(u.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    @Test
    void answersComeFromTheToolsAndChangesWaitForConfirmation() throws Exception {
        TestUser user = TestUsers.register(mvc);
        JsonNode start = call(user, get("/api/assistant"), null, 200);
        assertThat(start.get("messages")).isEmpty();
        assertThat(start.at("/usage/aiEnabled").asBoolean()).isFalse();
        assertThat(start.get("suggestions")).isNotEmpty();

        JsonNode safe = call(user, post("/api/assistant/chat"), Map.of("message", "How much can I spend today?"), 200);
        assertThat(safe.at("/reply/source").asText()).isEqualTo("RULES");
        assertThat(safe.at("/reply/content").asText()).startsWith("Safe to spend:");
        assertThat(safe.at("/reply/tools").toString()).contains("safe-to-spend");

        JsonNode add = call(user, post("/api/assistant/chat"), Map.of("message", "Add expense Rs. 450 for lunch"), 200);
        JsonNode action = add.at("/reply/actions/0");
        assertThat(action.get("status").asText()).isEqualTo("PENDING");
        assertThat(action.get("summary").asText()).contains("Rs. 450");
        String id = action.get("id").asText();
        assertThat(call(user, get("/api/transactions"), null, 200).toString()).doesNotContain("450.00");

        TestUser other = TestUsers.register(mvc);
        call(other, post("/api/assistant/actions/" + id + "/confirm"), null, 404);

        JsonNode done = call(user, post("/api/assistant/actions/" + id + "/confirm"), null, 200);
        assertThat(done.get("status").asText()).isEqualTo("DONE");
        assertThat(done.get("resultId").isNull()).isFalse();
        assertThat(call(user, get("/api/transactions"), null, 200).toString()).contains("450");
        call(user, post("/api/assistant/actions/" + id + "/confirm"), null, 400);

        JsonNode conv = call(user, get("/api/assistant"), null, 200);
        assertThat(conv.get("messages")).hasSize(4);
        assertThat(conv.at("/messages/3/actions/0/status").asText()).isEqualTo("DONE");

        call(user, post("/api/assistant/chat"), Map.of("message", " "), 400);
        call(user, delete("/api/assistant"), null, 204);
        assertThat(call(user, get("/api/assistant"), null, 200).get("messages")).isEmpty();
    }
}
