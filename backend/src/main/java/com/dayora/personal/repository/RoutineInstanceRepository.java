package com.dayora.personal.repository;

import com.dayora.personal.domain.RoutineInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoutineInstanceRepository extends JpaRepository<RoutineInstance, UUID> {

    Optional<RoutineInstance> findByIdAndUserId(UUID id, UUID userId);

    Optional<RoutineInstance> findByRoutineIdAndDate(UUID routineId, LocalDate date);

    /** Creates the day of a routine unless another request or the daily job has just done so. @return 1 when created */
    @Modifying
    @Query(value = """
            insert into routine_instances (user_id, routine_id, date) values (:userId, :routineId, :date)
            on conflict (routine_id, date) do nothing""", nativeQuery = true)
    int createIfMissing(UUID userId, UUID routineId, LocalDate date);

    List<RoutineInstance> findByUserIdAndDate(UUID userId, LocalDate date);

    List<RoutineInstance> findByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);
}
