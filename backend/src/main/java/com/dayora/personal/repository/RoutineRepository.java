package com.dayora.personal.repository;

import com.dayora.personal.domain.Routine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoutineRepository extends JpaRepository<Routine, UUID> {

    Optional<Routine> findByIdAndUserId(UUID id, UUID userId);

    List<Routine> findByUserIdOrderByTimeOfDayAscNameAsc(UUID userId);

    List<Routine> findByActiveTrue();
}
