package com.dayora.work.time.repository;

import com.dayora.work.time.domain.WorkShift;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkShiftRepository extends JpaRepository<WorkShift, UUID> {

    Optional<WorkShift> findByIdAndUserId(UUID id, UUID userId);

    List<WorkShift> findByUserIdOrderByStartTimeAsc(UUID userId);
}
