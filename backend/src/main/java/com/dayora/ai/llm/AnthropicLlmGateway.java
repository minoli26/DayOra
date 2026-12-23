package com.dayora.ai.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.api.AnthropicApi;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Claude through Spring AI (proposal §10). The API key comes from the environment ({@code ANTHROPIC_API_KEY}, filled
 * from a secrets manager in production) and is never logged. Each call has a timeout and is retried a few times with a
 * growing pause; a reply that never comes is reported as "no answer", never as an error page.
 */
@Component
public class AnthropicLlmGateway implements LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(AnthropicLlmGateway.class);

    private final AnthropicApi api;
    private final String largeModel;
    private final String smallModel;
    private final long timeoutSeconds;
    private final int retries;

    public AnthropicLlmGateway(@Value("${dayora.ai.anthropic-api-key:}") String apiKey,
                               @Value("${dayora.ai.model:claude-opus-5-5}") String largeModel,
                               @Value("${dayora.ai.small-model:claude-haiku-5-5}") String smallModel,
                               @Value("${dayora.ai.timeout-seconds:60}") long timeoutSeconds,
                               @Value("${dayora.ai.retries:2}") int retries) {
        this.api = apiKey == null || apiKey.isBlank() ? null : AnthropicApi.builder().apiKey(apiKey).build();
        this.largeModel = largeModel;
        this.smallModel = smallModel == null || smallModel.isBlank() ? largeModel : smallModel;
        this.timeoutSeconds = Math.max(5, timeoutSeconds);
        this.retries = Math.max(0, Math.min(5, retries));
    }

    @Override
    public boolean enabled() {
        return api != null;
    }

    /** The model used for a tier; the assistant (E27) needs the name for its own tool-calling client. */
    public String modelFor(LlmRequest.Tier tier) {
        return tier == LlmRequest.Tier.SMALL ? smallModel : largeModel;
    }

    /** A chat model for features that need more than one text reply (tool calling, streaming). Null without a key. */
    public AnthropicChatModel chatModel(LlmRequest.Tier tier, int maxTokens) {
        if (api == null) {
            return null;
        }
        // No temperature or thinking options: the default model runs adaptive thinking and rejects sampling settings.
        return AnthropicChatModel.builder().anthropicApi(api)
                .defaultOptions(AnthropicChatOptions.builder().model(modelFor(tier)).maxTokens(maxTokens).build())
                .build();
    }

    @Override
    public Optional<String> complete(UUID userId, LlmRequest request) {
        AnthropicChatModel model = chatModel(request.tier(), request.maxTokens());
        if (model == null) {
            return Optional.empty();
        }
        Prompt prompt = new Prompt(List.of(new SystemMessage(request.system()), new UserMessage(request.user())));
        for (int attempt = 0; attempt <= retries; attempt++) {
            try {
                ChatResponse response = CompletableFuture.supplyAsync(() -> model.call(prompt))
                        .get(timeoutSeconds, TimeUnit.SECONDS);
                String text = text(response);
                return text.isBlank() ? Optional.empty() : Optional.of(text);
            } catch (TimeoutException e) {
                log.warn("AI {} timed out after {} s (attempt {})", request.purpose(), timeoutSeconds, attempt + 1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            } catch (ExecutionException | RuntimeException e) {
                Throwable cause = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
                log.warn("AI {} failed (attempt {}): {}", request.purpose(), attempt + 1, cause.getMessage());
                if (!retryable(cause)) {
                    return Optional.empty();
                }
            }
            pause(attempt);
        }
        return Optional.empty();
    }

    static String text(ChatResponse response) {
        if (response == null || response.getResults() == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (Generation g : response.getResults()) {
            if (g.getOutput() != null && g.getOutput().getText() != null) {
                out.append(g.getOutput().getText());
            }
        }
        return out.toString().strip();
    }

    /** Wrong requests (400, 401, 403, 404) fail the same way again; overload, rate limits and network errors may not. */
    static boolean retryable(Throwable e) {
        String m = String.valueOf(e.getMessage());
        return !(m.contains("400") || m.contains("401") || m.contains("403") || m.contains("404")
                || m.contains("invalid_request_error") || m.contains("authentication_error"));
    }

    private static void pause(int attempt) {
        try {
            Thread.sleep(500L * (1L << attempt));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
