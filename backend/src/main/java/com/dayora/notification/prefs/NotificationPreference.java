package com.dayora.notification.prefs;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** Quiet hours and the daily summary email. Null start/end follow the sleep window in the profile. */
@Getter
@Setter
@Entity
@Table(name = "notification_preferences")
public class NotificationPreference extends UserOwnedEntity {

    @Column(name = "quiet_enabled", nullable = false)
    private boolean quietEnabled = true;

    @Column(name = "quiet_start")
    private LocalTime quietStart;

    @Column(name = "quiet_end")
    private LocalTime quietEnd;

    @Column(name = "daily_summary", nullable = false)
    private boolean dailySummary;

    @Column(name = "summary_time", nullable = false)
    private LocalTime summaryTime = LocalTime.of(7, 0);

    @Column(name = "last_summary_on")
    private LocalDate lastSummaryOn;
}
