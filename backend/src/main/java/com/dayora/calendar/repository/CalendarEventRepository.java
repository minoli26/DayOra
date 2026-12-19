package com.dayora.calendar.repository;

import com.dayora.calendar.domain.CalendarEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, UUID> {

    Optional<CalendarEvent> findByIdAndUserId(UUID id, UUID userId);

    /** One-off events in the window plus every repeating event that started before its end. */
    @Query("""
            select e from CalendarEvent e where e.userId = :userId and e.startAt < :to
              and (e.recurrence is not null or e.endAt >= :from)
            order by e.startAt""")
    List<CalendarEvent> findCandidates(UUID userId, Instant from, Instant to);
}
