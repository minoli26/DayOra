package com.dayora.finance.shared.domain;

import com.dayora.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A payment from one member to another that reduces what they owe (E06-03). */
@Getter
@Setter
@Entity
@Table(name = "settlements")
public class Settlement extends BaseEntity {

    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "from_user", nullable = false)
    private UUID fromUser;

    @Column(name = "to_user", nullable = false)
    private UUID toUser;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "settled_on", nullable = false)
    private LocalDate settledOn;

    private String note;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;
}
