package com.dayora.finance.transaction.repository;

import com.dayora.finance.transaction.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByUserIdOrderBySortOrderAscNameAsc(UUID userId);

    Optional<Category> findByIdAndUserId(UUID id, UUID userId);

    List<Category> findByUserIdAndParentId(UUID userId, UUID parentId);

    boolean existsByUserIdAndParentId(UUID userId, UUID parentId);
}
