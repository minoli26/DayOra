package com.dayora.ai.llm;

/**
 * One request to the language model.
 *
 * @param purpose   short name of the feature asking, e.g. {@code quiz}; used for logs, limits and caching
 * @param system    instructions; user data never goes here
 * @param user      the data the model works on, already reduced to what the task needs (privacy by design)
 * @param maxTokens upper bound of the reply
 * @param tier      {@link Tier#SMALL} for short, simple jobs: a smaller and cheaper model (E27-06)
 * @param cacheable the same request may be answered from the cache (E27-06)
 */
public record LlmRequest(String purpose, String system, String user, int maxTokens, Tier tier, boolean cacheable) {

    public enum Tier { LARGE, SMALL }

    public LlmRequest {
        if (maxTokens < 16) {
            throw new IllegalArgumentException("maxTokens too small");
        }
    }

    public static LlmRequest large(String purpose, String system, String user, int maxTokens) {
        return new LlmRequest(purpose, system, user, maxTokens, Tier.LARGE, true);
    }

    public static LlmRequest small(String purpose, String system, String user, int maxTokens) {
        return new LlmRequest(purpose, system, user, maxTokens, Tier.SMALL, true);
    }
}
