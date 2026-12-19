package com.dayora.insight.repository;

import com.dayora.insight.domain.InsightRuleSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InsightRuleSettingRepository extends JpaRepository<InsightRuleSetting, UUID> {

    List<InsightRuleSetting> findByUserId(UUID userId);

    Optional<InsightRuleSetting> findByUserIdAndRuleCode(UUID userId, String ruleCode);
}
