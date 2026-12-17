package com.dayora.personal.repository;

import com.dayora.personal.domain.PersonalTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PersonalTaskRepository extends JpaRepository<PersonalTask, UUID> {

    Optional<PersonalTask> findByIdAndUserId(UUID id, UUID userId);

    List<PersonalTask> findByUserIdAndDoneFalse(UUID userId);

    List<PersonalTask> findTop100ByUserIdAndDoneTrueOrderByCompletedAtDesc(UUID userId);

    List<PersonalTask> findByUserIdAndCreatedAtGreaterThanEqual(UUID userId, Instant from);

    List<PersonalTask> findByUserIdAndCompletedAtGreaterThanEqual(UUID userId, Instant from);

    @Query("select t from PersonalTask t where t.done = false and t.reminderMinutes is not null "
            + "and t.remindedAt is null and t.dueDate between :from and :to")
    List<PersonalTask> findReminderCandidates(LocalDate from, LocalDate to);
}
