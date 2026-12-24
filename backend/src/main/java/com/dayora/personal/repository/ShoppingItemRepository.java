package com.dayora.personal.repository;

import com.dayora.personal.domain.ShoppingItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;

public interface ShoppingItemRepository extends JpaRepository<ShoppingItem, UUID> {

    Optional<ShoppingItem> findByIdAndUserId(UUID id, UUID userId);

    /** The row, locked until the transaction ends, so a double click or a second device waits for the first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from ShoppingItem x where x.id = :id and x.userId = :userId")
    Optional<ShoppingItem> lockByIdAndUserId(UUID id, UUID userId);

    List<ShoppingItem> findByUserIdOrderByBoughtAscCreatedAtAsc(UUID userId);

    List<ShoppingItem> findByUserIdAndBoughtTrue(UUID userId);
}
