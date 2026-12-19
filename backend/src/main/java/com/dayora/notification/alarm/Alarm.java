package com.dayora.notification.alarm;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalTime;

/** An alarm of the clock page (E19-03). {@code daysMask} 0 = rings once, bit 0 = Monday. */
@Getter
@Setter
@Entity
@Table(name = "alarms")
public class Alarm extends UserOwnedEntity {

    @Column(nullable = false)
    private String label;

    @Column(name = "alarm_time", nullable = false)
    private LocalTime time;

    @Column(name = "days_mask", nullable = false)
    private short daysMask;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Sound sound = Sound.CLASSIC;

    /** Rings even during quiet hours. */
    @Column(nullable = false)
    private boolean urgent = true;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "next_at")
    private Instant nextAt;

    @Column(name = "snoozed_until")
    private Instant snoozedUntil;

    public enum Sound { CLASSIC, CHIME, DIGITAL, GENTLE }
}
