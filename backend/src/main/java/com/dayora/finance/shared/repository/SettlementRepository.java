package com.dayora.finance.shared.repository;

import com.dayora.finance.shared.domain.Settlement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SettlementRepository extends JpaRepository<Settlement, UUID> {

    List<Settlement> findByGroupIdOrderBySettledOnDescCreatedAtDesc(UUID groupId);
}
