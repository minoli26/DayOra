package com.dayora.work.time.repository;

import com.dayora.work.time.domain.Meeting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MeetingRepository extends JpaRepository<Meeting, UUID> {

    Optional<Meeting> findByIdAndUserId(UUID id, UUID userId);

    /** Meetings that overlap [from, to). */
    List<Meeting> findByUserIdAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(UUID userId, Instant to, Instant from);

    @Query("select m from Meeting m where m.reminderMinutes is not null and m.remindedAt is null "
            + "and m.startsAt > :now and m.startsAt <= :horizon")
    List<Meeting> findReminderCandidates(Instant now, Instant horizon);
}
