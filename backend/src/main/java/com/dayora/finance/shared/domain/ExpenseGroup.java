package com.dayora.finance.shared.domain;

import com.dayora.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** A roommate / boarding group that shares bills (E06-01). Visible to its ACTIVE members only. */
@Getter
@Setter
@Entity
@Table(name = "expense_groups")
public class ExpenseGroup extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;
}
