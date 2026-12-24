package com.dayora.ai.llm;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;
import com.dayora.support.FakeClaude;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The LLM gateway never fails a feature: without a key it is off, bad requests are not retried. */
class LlmGatewayTest {

    private static AnthropicLlmGateway gateway(String key, String url, String small, long seconds) {
        return new AnthropicLlmGateway(key, url, "claude-opus-5-5", small, 2000, seconds, 2);
    }

    @Test
    void readsTheAnswerBehindTheThinkingAndTriesAgainAfterAnOverload() {
        try (FakeClaude claude = new FakeClaude().fails(529).says("Fine.")) {
            assertThat(gateway("k", claude.url(), "", 20).complete(UUID.randomUUID(),
                    LlmRequest.small("t", "s", "u", 50))).contains("Fine.");
            assertThat(claude.requests()).hasSize(2);
            assertThat(claude.requests().get(0).get("max_tokens").asInt()).isEqualTo(2050);
        }
    }

    @Test
    void allAttemptsTogetherStayWithinTheTimeLimit() {
        try (FakeClaude claude = new FakeClaude().saysSlowly("a", 5000).saysSlowly("b", 5000)) {
            long start = System.nanoTime();
            assertThat(gateway("k", claude.url(), "", 1).complete(UUID.randomUUID(),
                    LlmRequest.small("t", "s", "u", 50))).isEmpty();
            assertThat(java.time.Duration.ofNanos(System.nanoTime() - start)).isLessThan(java.time.Duration.ofSeconds(3));
        }
    }

    @Test
    void withoutKeyTheGatewayIsOffAndAnswersNothing() {
        AnthropicLlmGateway off = gateway("", "http://localhost", "claude-haiku-5-5", 60);
        assertThat(off.enabled()).isFalse();
        assertThat(off.chatModel(LlmRequest.Tier.LARGE, 100)).isNull();
        assertThat(off.complete(UUID.randomUUID(), LlmRequest.small("t", "s", "u", 50))).isEmpty();
    }

    @Test
    void tiersPickTheModel() {
        AnthropicLlmGateway g = gateway("", "http://localhost", "claude-haiku-5-5", 60);
        assertThat(g.modelFor(LlmRequest.Tier.LARGE)).isEqualTo("claude-opus-5-5");
        assertThat(g.modelFor(LlmRequest.Tier.SMALL)).isEqualTo("claude-haiku-5-5");
        assertThat(gateway("", "http://localhost", "", 60).modelFor(LlmRequest.Tier.SMALL))
                .isEqualTo("claude-opus-5-5");
    }

    @Test
    void onlyTransientErrorsAreRetried() {
        assertThat(AnthropicLlmGateway.retryable(new RuntimeException("529 overloaded_error"))).isTrue();
        assertThat(AnthropicLlmGateway.retryable(new RuntimeException("Connection reset"))).isTrue();
        assertThat(AnthropicLlmGateway.retryable(new RuntimeException("401 authentication_error"))).isFalse();
        assertThat(AnthropicLlmGateway.retryable(new RuntimeException("400 invalid_request_error"))).isFalse();
    }

    @Test
    void textJoinsAllGenerations() {
        ChatResponse r = new ChatResponse(List.of(new Generation(new AssistantMessage("Hello ")),
                new Generation(new AssistantMessage("world"))));
        assertThat(AnthropicLlmGateway.text(r)).isEqualTo("Hello world");
        assertThat(AnthropicLlmGateway.text(null)).isEmpty();
    }

    @Test
    void requestNeedsRoomForAnAnswer() {
        assertThatThrownBy(() -> LlmRequest.large("t", "s", "u", 5)).isInstanceOf(IllegalArgumentException.class);
        assertThat(LlmRequest.small("t", "s", "u", 100).tier()).isEqualTo(LlmRequest.Tier.SMALL);
    }

    @Test
    void jsonObjectIsCutOutOfTheReply() {
        assertThat(LlmJson.object("Sure! {\"a\": 1} Hope that helps")).get()
                .satisfies(n -> assertThat(n.get("a").asInt()).isEqualTo(1));
        assertThat(LlmJson.object("no json here")).isEmpty();
        assertThat(LlmJson.object("{broken")).isEmpty();
        assertThat(LlmJson.object(null)).isEmpty();
        var n = LlmJson.object("{\"t\":\"  hi  \",\"n\":null,\"x\":3,\"long\":\"abcdef\"}").orElseThrow();
        assertThat(LlmJson.text(n, "t", 10)).isEqualTo("hi");
        assertThat(LlmJson.text(n, "n", 10)).isNull();
        assertThat(LlmJson.text(n, "x", 10)).isNull();
        assertThat(LlmJson.text(n, "long", 3)).isEqualTo("abc");
    }
}
