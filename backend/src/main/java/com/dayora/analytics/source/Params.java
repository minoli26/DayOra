package com.dayora.analytics.source;

import java.util.Map;

/** Reads thresholds of a rule. */
final class Params {

    private Params() {
    }

    static int whole(Map<String, Object> params, String name, int fallback) {
        return ((Number) params.getOrDefault(name, fallback)).intValue();
    }

    static double number(Map<String, Object> params, String name, double fallback) {
        return ((Number) params.getOrDefault(name, fallback)).doubleValue();
    }
}
