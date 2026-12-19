package com.dayora.calendar.repository;

import com.dayora.calendar.domain.CalendarPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CalendarPreferenceRepository extends JpaRepository<CalendarPreference, UUID> {

    Optional<CalendarPreference> findByUserId(UUID userId);
}
