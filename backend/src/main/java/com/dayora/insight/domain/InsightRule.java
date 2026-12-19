package com.dayora.insight.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A rule of the insight engine, stored in the database (E21-02). The {@code condition} is a Spring Expression over
 * the facts of {@code factSource}; thresholds from {@code params} are written as {@code #name}. Templates use
 * {@code {fact}} or {@code {fact|format}}. New rules are new rows and need no code.
 */
@Getter
@Setter
@Entity
@Table(name = "insight_rules")
public class InsightRule {

    @Id
    private String code;

    /** Group shown to the user and used as a filter, e.g. BUDGET. */
    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(name = "fact_source", nullable = false)
    private String factSource;

    @Column(nullable = false)
    private String condition;

    /** JSON object with the thresholds. */
    @Column(nullable = false)
    private String params = "{}";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Insight.Severity severity;

    /** Optional condition that raises the severity to CRITICAL. */
    @Column(name = "critical_when")
    private String criticalWhen;

    @Column(name = "title_template", nullable = false)
    private String titleTemplate;

    @Column(name = "message_template", nullable = false)
    private String messageTemplate;

    @Column(name = "reason_template", nullable = false)
    private String reasonTemplate;

    @Column(name = "action_kind")
    private String actionKind;

    @Column(name = "action_label")
    private String actionLabel;

    @Column(name = "action_link")
    private String actionLink;

    @Column(nullable = false)
    private boolean enabled = true;
}
