package com.dayora.study.academic.repository;

import com.dayora.study.academic.domain.LectureSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LectureSlotRepository extends JpaRepository<LectureSlot, UUID> {

    List<LectureSlot> findByModuleIdOrderByDayOfWeekAscStartTimeAsc(UUID moduleId);

    List<LectureSlot> findByModuleIdIn(Collection<UUID> moduleIds);

    Optional<LectureSlot> findByIdAndUserId(UUID id, UUID userId);
}
