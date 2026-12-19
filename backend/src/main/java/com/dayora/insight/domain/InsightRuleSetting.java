package com.dayora.insight.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A rule the user switched off (or back on) for themselves. */
@Getter
@Setter
@Entity
@Table(name = "insight_rule_settings")
public class InsightRuleSetting extends UserOwnedEntity {

    @Column(name = "rule_code", nullable = false)
    private String ruleCode;

    @Column(nullable = false)
    private boolean enabled;
}
