package com.dayora.finance.transaction.repository;

import com.dayora.finance.transaction.domain.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepository extends JpaRepository<Wallet, UUID> {

    List<Wallet> findByUserIdOrderByCreatedAtAsc(UUID userId);

    Optional<Wallet> findByIdAndUserId(UUID id, UUID userId);

    Optional<Wallet> findFirstByUserIdAndArchivedFalseOrderByCreatedAtAsc(UUID userId);
}
