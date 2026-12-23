package com.dayora.study.planner.repository;

import com.dayora.study.planner.domain.PlannerSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlannerSettingsRepository extends JpaRepository<PlannerSettings, UUID> {

    List<PlannerSettings> findByAutoReplanTrue();
}
