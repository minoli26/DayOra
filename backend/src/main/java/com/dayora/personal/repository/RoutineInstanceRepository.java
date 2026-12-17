package com.dayora.personal.repository;

import com.dayora.personal.domain.RoutineInstance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoutineInstanceRepository extends JpaRepository<RoutineInstance, UUID> {

    Optional<RoutineInstance> findByIdAndUserId(UUID id, UUID userId);

    Optional<RoutineInstance> findByRoutineIdAndDate(UUID routineId, LocalDate date);

    List<RoutineInstance> findByUserIdAndDate(UUID userId, LocalDate date);

    List<RoutineInstance> findByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);
}
