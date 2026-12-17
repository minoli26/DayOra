package com.dayora.personal.repository;

import com.dayora.personal.domain.HabitCheckin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabitCheckinRepository extends JpaRepository<HabitCheckin, UUID> {

    List<HabitCheckin> findByHabitIdInOrderByDateAsc(Collection<UUID> habitIds);

    Optional<HabitCheckin> findByHabitIdAndDate(UUID habitId, LocalDate date);

    long countByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);
}
