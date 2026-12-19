package com.dayora.cashflow;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CashFlowSettingsRepository extends JpaRepository<CashFlowSettings, UUID> {

    Optional<CashFlowSettings> findByUserId(UUID userId);
}
