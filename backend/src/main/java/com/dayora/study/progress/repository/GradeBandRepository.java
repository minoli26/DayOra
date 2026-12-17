package com.dayora.study.progress.repository;

import com.dayora.study.progress.domain.GradeBand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GradeBandRepository extends JpaRepository<GradeBand, UUID> {

    List<GradeBand> findByUserIdOrderByMinMarkDesc(UUID userId);

    void deleteByUserId(UUID userId);
}
