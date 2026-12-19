package com.dayora.calendar.repository;

import com.dayora.calendar.domain.CalendarEventException;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CalendarEventExceptionRepository extends JpaRepository<CalendarEventException, UUID> {

    List<CalendarEventException> findByUserIdAndEventIdIn(UUID userId, Collection<UUID> eventIds);

    Optional<CalendarEventException> findByEventIdAndOccurrenceDate(UUID eventId, LocalDate occurrenceDate);

    void deleteByEventId(UUID eventId);
}
