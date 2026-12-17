package com.dayora.finance.savings.repository;

import com.dayora.finance.savings.domain.GoalContribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface GoalContributionRepository extends JpaRepository<GoalContribution, UUID> {

    List<GoalContribution> findByGoalIdOrderByOccurredOnDescCreatedAtDesc(UUID goalId);

    @Query("select coalesce(sum(c.amount), 0) from GoalContribution c where c.goalId = :goalId")
    BigDecimal saved(UUID goalId);
}
