package com.dayora.finance.budget.repository;

import com.dayora.finance.budget.domain.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    List<Budget> findByUserIdOrderByCreatedAtAsc(UUID userId);

    List<Budget> findByUserIdAndActiveTrue(UUID userId);

    Optional<Budget> findByIdAndUserId(UUID id, UUID userId);
}
