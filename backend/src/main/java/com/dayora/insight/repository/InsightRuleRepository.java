package com.dayora.insight.repository;

import com.dayora.insight.domain.InsightRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InsightRuleRepository extends JpaRepository<InsightRule, String> {

    List<InsightRule> findByEnabledTrueOrderByCode();
}
