package com.dayora.insight.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** Money set aside for a bill with "Reserve now" (E21-05). Counts until the bill is paid or skipped. */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "bill_reservations")
public class BillReservation extends UserOwnedEntity {

    @Column(name = "bill_id", nullable = false, updatable = false)
    private UUID billId;

    @Column(nullable = false)
    private BigDecimal amount;
}
