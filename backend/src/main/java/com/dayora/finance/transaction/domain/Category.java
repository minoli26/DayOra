package com.dayora.finance.transaction.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** Expense category or sub-category (two levels). {@code system} marks the default tree (E02-03). */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "categories")
public class Category extends UserOwnedEntity {

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String icon = "circle";

    @Column(nullable = false)
    private String color = "#64748b";

    @Column(nullable = false)
    private boolean hidden;

    @Column(nullable = false)
    private boolean system;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
