package com.dayora.ai.llm;

import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * E27-06 the gateway every feature gets: identical requests are answered from the cache, the rest count against the
 * user's daily limit before they reach the model. When the limit is used up the reply is empty, so every feature
 * falls back to its non-AI path exactly as it does without an API key.
 */
@Primary
@Component
public class GuardedLlmGateway implements LlmGateway {

    private final AnthropicLlmGateway model;
    private final AiUsage usage;

    public GuardedLlmGateway(AnthropicLlmGateway model, AiUsage usage) {
        this.model = model;
        this.usage = usage;
    }

    @Override
    public boolean enabled() {
        return model.enabled();
    }

    @Override
    public Optional<String> complete(UUID userId, LlmRequest request) {
        if (!model.enabled()) {
            return Optional.empty();
        }
        String key = AiUsage.key(userId, request.purpose(), model.modelFor(request.tier()), request.system(),
                request.user(), String.valueOf(request.maxTokens()));
        if (request.cacheable()) {
            Optional<String> hit = usage.cached(userId, key);
            if (hit.isPresent()) {
                return hit;
            }
        }
        if (!usage.tryAcquire(userId)) {
            return Optional.empty();
        }
        Optional<String> reply = model.complete(userId, request);
        if (request.cacheable()) {
            reply.ifPresent(r -> usage.store(userId, key, r));
        }
        return reply;
    }

    @Scheduled(cron = "${dayora.jobs.ai-cache-purge:0 40 3 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    void purge() {
        usage.purgeExpired();
    }
}
