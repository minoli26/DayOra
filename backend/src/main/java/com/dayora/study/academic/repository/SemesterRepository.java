package com.dayora.study.academic.repository;

import com.dayora.study.academic.domain.Semester;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SemesterRepository extends JpaRepository<Semester, UUID> {

    List<Semester> findByUserIdOrderByStartDateDesc(UUID userId);

    Optional<Semester> findByIdAndUserId(UUID id, UUID userId);

    Optional<Semester> findByUserIdAndActiveTrue(UUID userId);
}
