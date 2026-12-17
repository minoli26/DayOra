package com.dayora.personal.repository;

import com.dayora.personal.domain.RoutineStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RoutineStepRepository extends JpaRepository<RoutineStep, UUID> {

    List<RoutineStep> findByRoutineIdOrderBySortOrderAsc(UUID routineId);

    List<RoutineStep> findByRoutineIdInOrderBySortOrderAsc(Collection<UUID> routineIds);
}
