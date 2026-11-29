package com.dayora.finance.recurring.repository;

import com.dayora.finance.recurring.domain.RecurringItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecurringItemRepository extends JpaRepository<RecurringItem, UUID> {

    List<RecurringItem> findByUserIdOrderByNameAsc(UUID userId);

    List<RecurringItem> findByActiveTrue();

    Optional<RecurringItem> findByIdAndUserId(UUID id, UUID userId);
}
