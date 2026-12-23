package com.dayora.study.rag.quiz.service;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * E12-04 the JSON Schema the language model must follow, and a validator for it. The schema text goes into the
 * prompt; {@link #violation} checks every rule of it on each question, so a malformed or ungrounded question
 * (wrong option count, answer index out of range, unknown source label) is dropped instead of shown.
 */
public final class QuizSchema {

    public static final String JSON_SCHEMA = """
            {
              "type": "object",
              "required": ["questions"],
              "properties": {
                "questions": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "required": ["type", "question", "answer", "explanation", "topic", "source"],
                    "properties": {
                      "type": {"enum": ["MCQ", "SHORT"]},
                      "question": {"type": "string", "minLength": 10, "maxLength": 400},
                      "options": {"type": "array", "items": {"type": "string", "minLength": 1, "maxLength": 200},
                                  "minItems": 4, "maxItems": 4, "uniqueItems": true},
                      "answer_index": {"type": "integer", "minimum": 0, "maximum": 3},
                      "answer": {"type": "string", "minLength": 1, "maxLength": 600},
                      "explanation": {"type": "string", "maxLength": 600},
                      "topic": {"type": "string", "minLength": 2, "maxLength": 60},
                      "source": {"type": "string", "pattern": "^S[0-9]+$"}
                    },
                    "if": {"properties": {"type": {"const": "MCQ"}}},
                    "then": {"required": ["options", "answer_index"]}
                  }
                }
              }
            }""";

    private QuizSchema() {
    }

    /** The first rule the question breaks, or empty when it is valid. */
    public static Optional<String> violation(JsonNode q, Set<String> sourceLabels) {
        if (q == null || !q.isObject()) {
            return Optional.of("not an object");
        }
        for (String f : new String[]{"type", "question", "answer", "explanation", "topic", "source"}) {
            if (!q.hasNonNull(f) || !q.get(f).isTextual()) {
                return Optional.of(f + " missing");
            }
        }
        String type = q.get("type").asText().toUpperCase(Locale.ROOT);
        if (!type.equals("MCQ") && !type.equals("SHORT")) {
            return Optional.of("type");
        }
        if (!length(q, "question", 10, 400) || !length(q, "answer", 1, 600) || !length(q, "explanation", 0, 600)
                || !length(q, "topic", 2, 60)) {
            return Optional.of("length");
        }
        String source = q.get("source").asText().trim();
        if (!source.matches("S[0-9]+") || !sourceLabels.contains(source)) {
            return Optional.of("source");
        }
        if (type.equals("MCQ")) {
            JsonNode options = q.get("options");
            if (options == null || !options.isArray() || options.size() != 4) {
                return Optional.of("options");
            }
            Set<String> seen = new HashSet<>();
            for (JsonNode o : options) {
                if (!o.isTextual() || o.asText().isBlank() || o.asText().length() > 200
                        || !seen.add(o.asText().trim().toLowerCase(Locale.ROOT))) {
                    return Optional.of("options");
                }
            }
            JsonNode idx = q.get("answer_index");
            if (idx == null || !idx.isInt() || idx.asInt() < 0 || idx.asInt() > 3) {
                return Optional.of("answer_index");
            }
        }
        return Optional.empty();
    }

    private static boolean length(JsonNode q, String field, int min, int max) {
        int n = q.get(field).asText().strip().length();
        return n >= min && n <= max;
    }
}
