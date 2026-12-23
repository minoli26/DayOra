package com.dayora.ai.llm;

import java.util.Optional;
import java.util.UUID;

/**
 * The only way DayOra features talk to a language model. Features never depend on a provider, so the model (or the
 * provider) can change in one place. Every feature must keep working when {@link #complete} returns empty: no API key,
 * the daily limit is used up, or the provider failed. Numbers shown to the user never come from here.
 */
public interface LlmGateway {

    /** A model is configured. When false, features use their non-AI path straight away. */
    boolean enabled();

    /** The model's text reply, or empty when there is none for any reason. Never throws. */
    Optional<String> complete(UUID userId, LlmRequest request);
}
