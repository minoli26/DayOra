package com.dayora.notification;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * In-app notification shown in the notification centre (E19-02). Push, email and live delivery start from
 * {@link NotificationCreatedEvent}.
 */
@Getter
@Setter
@Entity
@Table(name = "notifications")
public class Notification extends UserOwnedEntity {

    @Column(nullable = false)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity = Severity.INFO;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String message;

    private String link;

    /** What the notification is about, e.g. REMINDER or ALARM (both can be snoozed from the notification). */
    @Column(name = "source_type")
    private String sourceType;

    @Column(name = "source_id")
    private java.util.UUID sourceId;

    @Column(name = "read_at")
    private Instant readAt;

    public enum Severity { INFO, WARNING, CRITICAL }
}
