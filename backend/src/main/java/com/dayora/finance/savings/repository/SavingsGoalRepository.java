package com.dayora.finance.savings.repository;

import com.dayora.finance.savings.domain.SavingsGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, UUID> {

    List<SavingsGoal> findByUserIdOrderByDeadlineAsc(UUID userId);

    Optional<SavingsGoal> findByIdAndUserId(UUID id, UUID userId);

    /** The row, locked until the transaction ends, so a double click or a second device waits for the first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from SavingsGoal x where x.id = :id and x.userId = :userId")
    Optional<SavingsGoal> lockByIdAndUserId(UUID id, UUID userId);
}
