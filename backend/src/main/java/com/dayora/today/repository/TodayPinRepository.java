package com.dayora.today.repository;

import com.dayora.today.domain.TodayPin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TodayPinRepository extends JpaRepository<TodayPin, UUID> {

    List<TodayPin> findByUserIdOrderByCreatedAtAsc(UUID userId);
}
