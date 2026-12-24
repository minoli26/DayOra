package com.dayora.study.planner.repository;

import com.dayora.study.planner.domain.PlanBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlanBlockRepository extends JpaRepository<PlanBlock, UUID> {

    Optional<PlanBlock> findByIdAndUserId(UUID id, UUID userId);

    List<PlanBlock> findByUserIdOrderByStartAt(UUID userId);

    List<PlanBlock> findByUserIdAndStatus(UUID userId, PlanBlock.Status status);

    List<PlanBlock> findByUserIdAndEndAtAfterOrderByStartAt(UUID userId, Instant after);

    List<PlanBlock> findByUserIdAndItemId(UUID userId, UUID itemId);

    List<PlanBlock> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

    boolean existsByUserIdAndStatus(UUID userId, PlanBlock.Status status);
}
