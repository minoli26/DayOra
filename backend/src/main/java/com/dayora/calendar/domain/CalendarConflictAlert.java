package com.dayora.calendar.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Remembers that a clash between two items was already reported, so the user is told only once. */
@Getter
@Setter
@Entity
@Table(name = "calendar_conflict_alerts")
public class CalendarConflictAlert extends UserOwnedEntity {

    @Column(name = "pair_key", nullable = false)
    private String pairKey;
}
