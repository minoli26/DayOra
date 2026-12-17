package com.dayora.personal.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A habit to check in on most days (E17-04). */
@Getter
@Setter
@Entity
@Table(name = "habits")
public class Habit extends UserOwnedEntity {

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String color;

    @Column(name = "target_per_week", nullable = false)
    private short targetPerWeek = 7;

    @Column(nullable = false)
    private boolean archived;
}
