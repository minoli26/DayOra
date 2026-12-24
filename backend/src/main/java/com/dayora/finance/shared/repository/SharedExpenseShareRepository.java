package com.dayora.finance.shared.repository;

import com.dayora.finance.shared.domain.SharedExpenseShare;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface SharedExpenseShareRepository extends JpaRepository<SharedExpenseShare, UUID> {

    List<SharedExpenseShare> findBySharedExpenseIdIn(Collection<UUID> expenseIds);

    /** The share, locked until the transaction ends, so it can be recorded only once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SharedExpenseShare s where s.sharedExpenseId = :expenseId and s.userId = :userId")
    Optional<SharedExpenseShare> lockShare(UUID expenseId, UUID userId);
}
