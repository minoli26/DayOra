package com.dayora.assistant;

import static com.dayora.support.TestUsers.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.FakeClaude;
import com.dayora.support.TestUsers;
import com.dayora.support.TestUsers.TestUser;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** E27 with a model: the real client talks to a local stand-in for the Claude API. */
class AssistantAiIT extends AbstractIntegrationTest {

    private static final FakeClaude CLAUDE = new FakeClaude();

    @DynamicPropertySource
    static void model(DynamicPropertyRegistry r) {
        r.add("dayora.ai.anthropic-api-key", () -> "test-key");
        r.add("dayora.ai.base-url", CLAUDE::url);
    }

    private TestUser user;

    @BeforeEach
    void setUp() throws Exception {
        CLAUDE.reset();
        user = TestUsers.register(mvc);
    }

    private JsonNode call(MockHttpServletRequestBuilder req, Object body, int expected) throws Exception {
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        String res = mvc.perform(user.auth(req)).andExpect(status().is(expected)).andReturn().getResponse()
                .getContentAsString();
        return res.isBlank() ? null : TestUsers.read(res);
    }

    private JsonNode ask(String message) throws Exception {
        return call(post("/api/assistant/chat"), Map.of("message", message), 200).get("reply");
    }

    private JsonNode spend(String amount) throws Exception {
        CLAUDE.calls("proposeExpense", Map.of("amount", Double.valueOf(amount), "note", "lunch")).says("Please confirm.");
        JsonNode r = ask("Add expense Rs. " + amount + " for lunch");
        return call(post("/api/assistant/actions/" + r.at("/actions/0/id").asText() + "/confirm"), null, 200);
    }

    @Test
    void theAnswerIsReadAlsoWhenTheModelThinksFirst() throws Exception {
        CLAUDE.says("You can ask me about money and time.");
        JsonNode r = ask("What can you do?");
        assertThat(r.get("source").asText()).isEqualTo("AI");
        assertThat(r.get("content").asText()).isEqualTo("You can ask me about money and time.");
        JsonNode sent = CLAUDE.requests().get(0);
        assertThat(sent.has("temperature")).isFalse();
        assertThat(sent.get("max_tokens").asInt()).as("room for thinking and the answer").isGreaterThan(1500);
    }

    @Test
    void theSavedAnswerIsUsedOnlyWhileTheDataIsTheSame() throws Exception {
        spend("450");
        call(delete("/api/assistant"), null, 204);
        CLAUDE.reset();
        CLAUDE.calls("getSpendingSummary", Map.of("days", 7)).says("You spent Rs. 450.");
        assertThat(ask("How much did I spend this week?").get("source").asText()).isEqualTo("AI");
        call(delete("/api/assistant"), null, 204);
        JsonNode again = ask("How much did I spend this week?");
        assertThat(again.get("source").asText()).isEqualTo("CACHE");
        assertThat(again.get("content").asText()).isEqualTo("You spent Rs. 450.");
        assertThat(again.get("tools").toString()).contains("spending");

        String tx = call(get("/api/transactions"), null, 200).at("/items/0/id").asText();
        call(delete("/api/transactions/" + tx), null, 204);
        call(delete("/api/assistant"), null, 204);
        CLAUDE.calls("getSpendingSummary", Map.of("days", 7)).says("You spent nothing.");
        JsonNode fresh = ask("How much did I spend this week?");
        assertThat(fresh.get("content").asText()).isEqualTo("You spent nothing.");
        assertThat(fresh.get("source").asText()).isEqualTo("AI");
    }

    @Test
    void aFailureAfterAProposalLeavesOneProposal() throws Exception {
        CLAUDE.calls("proposeExpense", Map.of("amount", 450, "note", "lunch")).fails(400);
        JsonNode r = ask("Add expense Rs. 450 for lunch");
        assertThat(r.get("source").asText()).isEqualTo("RULES");
        assertThat(r.get("actions")).hasSize(1);
    }

    @Test
    void aShortOverloadIsTriedAgain() throws Exception {
        CLAUDE.fails(529).says("Hello again.");
        assertThat(ask("Hello").get("content").asText()).isEqualTo("Hello again.");
    }

    @Test
    void theAnswerArrivesInParts() throws Exception {
        CLAUDE.calls("getSafeToSpend", Map.of()).says("You can spend a little today.");
        MvcResult started = mvc.perform(user.auth(post("/api/assistant/chat/stream")).accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("message", "What can I spend?"))))
                .andExpect(request().asyncStarted()).andReturn();
        started.getAsyncResult(20_000);
        String body = mvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(body.split("event:text")).as("several parts").hasSizeGreaterThan(3);
        String done = body.substring(body.indexOf("event:done"));
        JsonNode reply = TestUsers.read(done.substring(done.indexOf("data:") + 5).strip()).get("reply");
        assertThat(reply.get("content").asText()).isEqualTo("You can spend a little today.");
        assertThat(reply.get("source").asText()).isEqualTo("AI");
        assertThat(call(get("/api/assistant"), null, 200).get("messages")).hasSize(2);
    }

    @Test
    void theStreamNeedsALogin() throws Exception {
        mvc.perform(post("/api/assistant/chat/stream").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("message", "Hello")))).andExpect(status().isUnauthorized());
    }

    @Test
    void namesStayPrivate() throws Exception {
        CLAUDE.says("Hello!");
        ask("I am reachable at someone@example.com");
        assertThat(CLAUDE.requests().get(0).toString()).doesNotContain("someone@example.com");
    }
}
