package com.dayora.finance.shared.repository;

import com.dayora.finance.shared.domain.SharedExpenseShare;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SharedExpenseShareRepository extends JpaRepository<SharedExpenseShare, UUID> {

    List<SharedExpenseShare> findBySharedExpenseIdIn(Collection<UUID> expenseIds);

    Optional<SharedExpenseShare> findBySharedExpenseIdAndUserId(UUID expenseId, UUID userId);
}
