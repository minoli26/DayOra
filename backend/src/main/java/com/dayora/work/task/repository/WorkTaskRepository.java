package com.dayora.work.task.repository;

import com.dayora.work.task.domain.WorkTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkTaskRepository extends JpaRepository<WorkTask, UUID> {

    Optional<WorkTask> findByIdAndUserId(UUID id, UUID userId);

    List<WorkTask> findByUserId(UUID userId);

    List<WorkTask> findByUserIdAndParentIdIsNull(UUID userId);

    List<WorkTask> findByUserIdAndParentIdIsNullAndStatusOrderBySortOrderAsc(UUID userId, WorkTask.Status status);

    List<WorkTask> findByParentIdInOrderBySortOrderAscCreatedAtAsc(Collection<UUID> parentIds);

    List<WorkTask> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);
}
