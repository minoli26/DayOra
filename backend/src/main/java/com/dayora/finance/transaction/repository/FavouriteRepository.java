package com.dayora.finance.transaction.repository;

import com.dayora.finance.transaction.domain.Favourite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FavouriteRepository extends JpaRepository<Favourite, UUID> {

    List<Favourite> findByUserIdOrderByUseCountDescLabelAsc(UUID userId);

    Optional<Favourite> findByIdAndUserId(UUID id, UUID userId);
}
