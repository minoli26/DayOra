package com.dayora.work.time.repository;

import com.dayora.work.time.domain.TimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TimeEntryRepository extends JpaRepository<TimeEntry, UUID> {

    Optional<TimeEntry> findByIdAndUserId(UUID id, UUID userId);

    Optional<TimeEntry> findByUserIdAndEndedAtIsNull(UUID userId);

    List<TimeEntry> findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(UUID userId, Instant from, Instant to);

    /** Entries that overlap [from, to); a running entry counts as running until now. */
    @Query("select e from TimeEntry e where e.userId = :userId and e.startedAt < :to "
            + "and (e.endedAt is null or e.endedAt > :from) order by e.startedAt asc")
    List<TimeEntry> findOverlapping(UUID userId, Instant from, Instant to);
}
