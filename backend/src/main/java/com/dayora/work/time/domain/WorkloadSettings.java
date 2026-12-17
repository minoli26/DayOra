package com.dayora.work.time.domain;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** The user's weekly hour limit for the workload view (E16-05). */
@Getter
@Setter
@Entity
@Table(name = "workload_settings")
public class WorkloadSettings extends UserOwnedEntity {

    public static final int DEFAULT_LIMIT_HOURS = 60;

    @Column(name = "weekly_limit_hours", nullable = false)
    private int weeklyLimitHours = DEFAULT_LIMIT_HOURS;
}
