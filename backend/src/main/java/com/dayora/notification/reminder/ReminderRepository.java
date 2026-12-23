package com.dayora.notification.reminder;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReminderRepository extends JpaRepository<Reminder, UUID> {

    List<Reminder> findByUserIdOrderByFireAtAsc(UUID userId);

    List<Reminder> findByUserIdAndItemIdOrderByOffsetMinutesDesc(UUID userId, String itemId);

    Optional<Reminder> findByIdAndUserId(UUID id, UUID userId);

    @Query("select r.id from Reminder r where r.fireAt <= :now or r.snoozedUntil <= :now order by r.fireAt")
    List<UUID> dueIds(Instant now);

    /** The row, locked until the transaction ends, so two runs of the job never handle it at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from Reminder x where x.id = :id")
    Optional<Reminder> lockById(UUID id);

    /** Reminders whose item may have moved: still waiting, or fired recently enough that it could be rescheduled. */
    @Query("select r.id from Reminder r where r.fireAt > :now or (r.fireAt is null and r.eventAt > :since)")
    List<UUID> idsToResync(Instant now, Instant since);

    @Modifying
    @Query("delete from Reminder r where r.fireAt is null and r.snoozedUntil is null and r.eventAt < :before")
    int deleteFinished(Instant before);
}
