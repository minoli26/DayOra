package com.dayora.cashflow;

import com.dayora.common.domain.Money;
import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Safety buffer and smoothing factor (E22-03, E22-04). */
@Getter
@Setter
@Entity
@Table(name = "cash_flow_settings")
public class CashFlowSettings extends UserOwnedEntity {

    public static final BigDecimal DEFAULT_FACTOR = new BigDecimal("0.30");

    @Column(nullable = false)
    private BigDecimal buffer = Money.ZERO;

    @Column(name = "smoothing_factor", nullable = false)
    private BigDecimal smoothingFactor = DEFAULT_FACTOR;
}
