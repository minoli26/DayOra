package com.dayora.personal.repository;

import com.dayora.personal.domain.ShoppingItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShoppingItemRepository extends JpaRepository<ShoppingItem, UUID> {

    Optional<ShoppingItem> findByIdAndUserId(UUID id, UUID userId);

    List<ShoppingItem> findByUserIdOrderByBoughtAscCreatedAtAsc(UUID userId);

    List<ShoppingItem> findByUserIdAndBoughtTrue(UUID userId);
}
