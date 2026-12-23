package com.dayora.ai.llm;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** E27-06 cost control in front of every AI feature. */
class GuardedLlmGatewayTest {

    private final UUID user = UUID.randomUUID();
    private final LlmRequest req = LlmRequest.small("explain", "Explain briefly.", "Why is my score low?", 200);

    @Test
    void aCachedAnswerCostsNoRequest() {
        AnthropicLlmGateway model = mock(AnthropicLlmGateway.class);
        AiUsage usage = mock(AiUsage.class);
        when(model.enabled()).thenReturn(true);
        when(model.modelFor(any())).thenReturn("small");
        when(usage.cached(eq(user), anyString())).thenReturn(Optional.of("cached"));
        assertThat(new GuardedLlmGateway(model, usage).complete(user, req)).contains("cached");
        verify(usage, never()).tryAcquire(any());
        verify(model, never()).complete(any(), any());
    }

    @Test
    void theDailyLimitStopsTheCallAndTheFeatureFallsBack() {
        AnthropicLlmGateway model = mock(AnthropicLlmGateway.class);
        AiUsage usage = mock(AiUsage.class);
        when(model.enabled()).thenReturn(true);
        when(model.modelFor(any())).thenReturn("small");
        when(usage.cached(eq(user), anyString())).thenReturn(Optional.empty());
        when(usage.tryAcquire(user)).thenReturn(false);
        assertThat(new GuardedLlmGateway(model, usage).complete(user, req)).isEmpty();
        verify(model, never()).complete(any(), any());
    }

    @Test
    void aNewAnswerIsCountedAndStored() {
        AnthropicLlmGateway model = mock(AnthropicLlmGateway.class);
        AiUsage usage = mock(AiUsage.class);
        when(model.enabled()).thenReturn(true);
        when(model.modelFor(any())).thenReturn("small");
        when(usage.cached(eq(user), anyString())).thenReturn(Optional.empty());
        when(usage.tryAcquire(user)).thenReturn(true);
        when(model.complete(user, req)).thenReturn(Optional.of("fresh"));
        assertThat(new GuardedLlmGateway(model, usage).complete(user, req)).contains("fresh");
        verify(usage).store(eq(user), anyString(), eq("fresh"));
    }

    @Test
    void keysDependOnEveryPart() {
        assertThat(AiUsage.key(user, "a", "b")).isEqualTo(AiUsage.key(user, "a", "b"))
                .isNotEqualTo(AiUsage.key(user, "ab", "")).isNotEqualTo(AiUsage.key(UUID.randomUUID(), "a", "b"));
    }
}
