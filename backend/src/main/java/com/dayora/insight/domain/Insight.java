package com.dayora.insight.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** One piece of advice, with the reason and the data it was based on (E21-01). */
@Getter
@Setter
@Entity
@Table(name = "insights")
public class Insight extends UserOwnedEntity {

    public enum Severity {
        INFO, WARNING, CRITICAL;

        /** Weight used for ranking (E21-08). */
        public int weight() {
            return ordinal() + 1;
        }
    }

    public enum Status { NEW, SEEN, DISMISSED, ACTED }

    @Column(name = "rule_code", nullable = false)
    private String ruleCode;

    @Column(nullable = false)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Column(nullable = false)
    private String title;

    /** Filled from the rule's template. */
    @Column(nullable = false)
    private String message;

    /** The same message in friendlier words, written by the LLM when it is available (E21-09). */
    @Column(name = "friendly_message")
    private String friendlyMessage;

    @Column(nullable = false)
    private String reason;

    /** JSON of the facts at the time of the evaluation. */
    @Column(nullable = false)
    private String snapshot;

    @Column(name = "action_kind")
    private String actionKind;

    @Column(name = "action_label")
    private String actionLabel;

    @Column(name = "action_link")
    private String actionLink;

    /** Rule + thing + period. The same situation never produces a second insight (E21-03). */
    @Column(name = "dedupe_key", nullable = false, updatable = false)
    private String dedupeKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.NEW;

    /** The user's feedback; null = none yet (E21-07). */
    private Boolean useful;

    /** Set when the situation is over; the insight leaves the feed. */
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public boolean open() {
        return resolvedAt == null && (status == Status.NEW || status == Status.SEEN);
    }
}
