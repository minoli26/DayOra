package com.dayora.insight.rule;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Supplies the facts that rules are checked against. Every figure an insight shows comes from here: deterministic,
 * tested code, never the LLM. Rules refer to a source by {@link #name()}.
 */
public interface FactSource {

    String name();

    /** Changes after which the facts may be different. */
    Set<Trigger> triggers();

    /** @param params thresholds of the rule, e.g. how many days to look ahead */
    List<Fact> facts(UUID userId, Map<String, Object> params);

    /**
     * One thing to check, e.g. one budget in its current week.
     *
     * @param key    identifies the thing and its period; a rule produces at most one insight per key
     * @param values names used in conditions and templates
     */
    record Fact(String key, Map<String, Object> values) {
    }
}
