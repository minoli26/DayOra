package com.dayora.work.time.repository;

import com.dayora.work.time.domain.WorkloadSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WorkloadSettingsRepository extends JpaRepository<WorkloadSettings, UUID> {

    Optional<WorkloadSettings> findByUserId(UUID userId);
}
