package com.dayora.calendar.repository;

import com.dayora.calendar.domain.CalendarConflictAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CalendarConflictAlertRepository extends JpaRepository<CalendarConflictAlert, UUID> {

    boolean existsByUserIdAndPairKey(UUID userId, String pairKey);
}
