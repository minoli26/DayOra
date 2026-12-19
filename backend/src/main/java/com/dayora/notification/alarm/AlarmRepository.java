package com.dayora.notification.alarm;

import org.springframework.data.jpa.repository.JpaRepository;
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
}
