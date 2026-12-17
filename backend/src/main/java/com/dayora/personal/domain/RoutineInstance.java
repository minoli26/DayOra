package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A routine on one day; completedAt is set when every step is checked. */
@Getter
@Setter
@Entity
@Table(name = "routine_instances")
public class RoutineInstance extends UserOwnedEntity {

    @Column(name = "routine_id", nullable = false)
    private UUID routineId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "completed_at")
    private Instant completedAt;
}
