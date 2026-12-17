package com.dayora.study.material.repository;

import com.dayora.study.material.domain.LectureMaterial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LectureMaterialRepository extends JpaRepository<LectureMaterial, UUID> {

    Optional<LectureMaterial> findByIdAndUserId(UUID id, UUID userId);

    List<LectureMaterial> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<LectureMaterial> findByUserIdAndModuleIdOrderByWeekNoAscCreatedAtDesc(UUID userId, UUID moduleId);

    boolean existsByFileKey(String fileKey);
}
