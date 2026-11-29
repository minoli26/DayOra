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
 * In-app notification (budget alerts, bill reminders). The full notification centre, push and email delivery
 * are built on top of this in Sprint 3 (E19).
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

    @Column(name = "read_at")
    private Instant readAt;

    public enum Severity { INFO, WARNING, CRITICAL }
}
