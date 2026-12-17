package com.dayora.finance.smartentry.repository;

import com.dayora.finance.smartentry.domain.SmartEntryCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SmartEntryCorrectionRepository extends JpaRepository<SmartEntryCorrection, UUID> {

    List<SmartEntryCorrection> findTop500ByUserIdOrderByCreatedAtDesc(UUID userId);

    long countByUserId(UUID userId);

    @Query("select distinct c.userId from SmartEntryCorrection c")
    List<UUID> findUserIds();
}
