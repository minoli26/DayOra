package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** A habit done on one day. */
@Getter
@Setter
@Entity
@Table(name = "habit_checkins")
public class HabitCheckin extends UserOwnedEntity {

    @Column(name = "habit_id", nullable = false)
    private UUID habitId;

    @Column(nullable = false)
    private LocalDate date;
}
