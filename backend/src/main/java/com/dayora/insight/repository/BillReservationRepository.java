package com.dayora.insight.repository;

import com.dayora.insight.domain.BillReservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillReservationRepository extends JpaRepository<BillReservation, UUID> {

    List<BillReservation> findByUserId(UUID userId);

    Optional<BillReservation> findByUserIdAndBillId(UUID userId, UUID billId);
}
