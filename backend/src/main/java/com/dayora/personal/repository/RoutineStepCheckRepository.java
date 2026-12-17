package com.dayora.personal.repository;

import com.dayora.personal.domain.RoutineStepCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoutineStepCheckRepository extends JpaRepository<RoutineStepCheck, UUID> {

    List<RoutineStepCheck> findByInstanceIdIn(Collection<UUID> instanceIds);

    Optional<RoutineStepCheck> findByInstanceIdAndStepId(UUID instanceId, UUID stepId);
}
