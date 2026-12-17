package com.dayora.personal.repository;

import com.dayora.personal.domain.Habit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitRepository extends JpaRepository<Habit, UUID> {

    Optional<Habit> findByIdAndUserId(UUID id, UUID userId);

    List<Habit> findByUserIdAndArchivedFalseOrderByCreatedAtAsc(UUID userId);
}
