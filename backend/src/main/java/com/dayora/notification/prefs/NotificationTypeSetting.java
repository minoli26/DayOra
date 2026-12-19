package com.dayora.notification.prefs;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Channels of one notification type; a missing row means the defaults. */
@Getter
@Setter
@Entity
@Table(name = "notification_type_settings")
public class NotificationTypeSetting extends UserOwnedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private boolean push;

    @Column(nullable = false)
    private boolean email;
}
