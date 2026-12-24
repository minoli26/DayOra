package com.dayora.work.time.repository;

import com.dayora.work.time.domain.Meeting;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface MeetingRepository extends JpaRepository<Meeting, UUID> {

    Optional<Meeting> findByIdAndUserId(UUID id, UUID userId);

    /** Meetings that overlap [from, to). */
    List<Meeting> findByUserIdAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(UUID userId, Instant to, Instant from);

    /** Locked for this server; rows another server is working on are left out, so nobody is reminded twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select m from Meeting m where m.reminderMinutes is not null and m.remindedAt is null "
            + "and m.startsAt > :now and m.startsAt <= :horizon")
    List<Meeting> findReminderCandidates(Instant now, Instant horizon);
}
