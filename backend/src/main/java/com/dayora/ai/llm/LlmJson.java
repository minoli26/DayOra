package com.dayora.ai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Optional;

/** Reads the one JSON object a model was asked to reply with. Anything that is not valid JSON is rejected. */
public final class LlmJson {

    private static final ObjectMapper JSON = new ObjectMapper();

    private LlmJson() {
    }

    public static Optional<JsonNode> object(String reply) {
        if (reply == null) {
            return Optional.empty();
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Optional.empty();
        }
        try {
            JsonNode n = JSON.readTree(reply.substring(start, end + 1));
            return n != null && n.isObject() ? Optional.of(n) : Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** A trimmed string field, or null when it is missing, not text or blank. */
    public static String text(JsonNode n, String field, int maxLength) {
        JsonNode v = n == null ? null : n.get(field);
        if (v == null || !v.isTextual()) {
            return null;
        }
        String s = v.asText().strip();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        return s.length() <= maxLength ? s : s.substring(0, maxLength);
    }
}
