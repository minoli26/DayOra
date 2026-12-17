package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** One step of a routine. */
@Getter
@Setter
@Entity
@Table(name = "routine_steps")
public class RoutineStep extends UserOwnedEntity {

    @Column(name = "routine_id", nullable = false)
    private UUID routineId;

    @Column(nullable = false)
    private String title;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
