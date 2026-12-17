package com.dayora.study.academic.repository;

import com.dayora.study.academic.domain.StudyModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudyModuleRepository extends JpaRepository<StudyModule, UUID> {

    List<StudyModule> findByUserIdAndSemesterIdOrderByCodeAsc(UUID userId, UUID semesterId);

    List<StudyModule> findByUserIdOrderByCodeAsc(UUID userId);

    List<StudyModule> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

    Optional<StudyModule> findByIdAndUserId(UUID id, UUID userId);

    boolean existsBySemesterIdAndCodeIgnoreCase(UUID semesterId, String code);
}
