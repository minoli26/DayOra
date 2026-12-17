package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A routine of ordered steps on some weekdays (E17-03). */
@Getter
@Setter
@Entity
@Table(name = "routines")
public class Routine extends UserOwnedEntity {

    public enum TimeOfDay { MORNING, AFTERNOON, EVENING }

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "time_of_day", nullable = false)
    private TimeOfDay timeOfDay = TimeOfDay.MORNING;

    /** Bit 0 = Monday ... bit 6 = Sunday. */
    @Column(name = "days_mask", nullable = false)
    private short daysMask;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes = 15;

    @Column(nullable = false)
    private boolean active = true;
}
