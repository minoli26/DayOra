package com.dayora.insight.rule;

import com.dayora.insight.domain.Insight.Severity;

/**
 * Feedback-based ranking (E21-08): {@code rank = severity weight x usefulness of the rule for this user}.
 * Usefulness runs from 0 to 2 and starts at 1. One extra "useful" and one extra "not useful" vote are assumed, so a
 * single click never silences a rule.
 */
public final class InsightRanking {

    private InsightRanking() {
    }

    public static double usefulness(long useful, long notUseful) {
        return 2.0 * (useful + 1) / (useful + notUseful + 2);
    }

    public static double rank(Severity severity, double usefulness) {
        return severity.weight() * usefulness;
    }
}
