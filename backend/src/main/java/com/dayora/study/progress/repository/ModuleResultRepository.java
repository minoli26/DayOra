package com.dayora.study.progress.repository;

import com.dayora.study.progress.domain.ModuleResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModuleResultRepository extends JpaRepository<ModuleResult, UUID> {

    List<ModuleResult> findByUserId(UUID userId);

    Optional<ModuleResult> findByUserIdAndModuleId(UUID userId, UUID moduleId);
}
