package com.dayora.notification.alarm;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlarmRepository extends JpaRepository<Alarm, UUID> {

    List<Alarm> findByUserIdOrderByTimeAsc(UUID userId);

    Optional<Alarm> findByIdAndUserId(UUID id, UUID userId);

    long countByUserId(UUID userId);

    @Query("select a.id from Alarm a where a.nextAt <= :now or a.snoozedUntil <= :now")
    List<UUID> dueIds(Instant now);

    /** The row, locked until the transaction ends, so two runs of the job never handle it at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from Alarm x where x.id = :id")
    Optional<Alarm> lockById(UUID id);
}
