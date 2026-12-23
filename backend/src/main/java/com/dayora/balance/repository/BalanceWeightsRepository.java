package com.dayora.balance.repository;

import com.dayora.balance.domain.BalanceWeights;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BalanceWeightsRepository extends JpaRepository<BalanceWeights, UUID> {
}
