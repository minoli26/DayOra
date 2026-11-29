package com.dayora.finance.shared.repository;

import com.dayora.finance.shared.domain.SharedExpense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SharedExpenseRepository extends JpaRepository<SharedExpense, UUID> {

    List<SharedExpense> findByGroupIdOrderByExpenseDateDescCreatedAtDesc(UUID groupId);

    Optional<SharedExpense> findByIdAndGroupId(UUID id, UUID groupId);
}
