package com.dayora.insight.repository;

import com.dayora.insight.domain.Insight;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InsightRepository extends JpaRepository<Insight, UUID> {

    Optional<Insight> findByIdAndUserId(UUID id, UUID userId);

    Optional<Insight> findByUserIdAndDedupeKey(UUID userId, String dedupeKey);

    List<Insight> findByUserIdAndRuleCodeAndResolvedAtIsNull(UUID userId, String ruleCode);

    List<Insight> findByUserIdAndResolvedAtIsNull(UUID userId);

    List<Insight> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable page);

    interface RuleFeedback {
        String getRuleCode();

        long getUseful();

        long getNotUseful();
    }

    /** How often the user found each rule useful or not (E21-08). */
    @Query("""
            select i.ruleCode as ruleCode, sum(case when i.useful = true then 1 else 0 end) as useful,
                   sum(case when i.useful = false then 1 else 0 end) as notUseful
            from Insight i where i.userId = :userId and i.useful is not null group by i.ruleCode""")
    List<RuleFeedback> feedback(UUID userId);
}
