package com.dayora.notification.push;

import com.dayora.common.domain.UserOwnedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** One browser or phone that agreed to receive push notifications. */
@Getter
@Setter
@Entity
@Table(name = "push_subscriptions")
public class PushSubscription extends UserOwnedEntity {

    @Column(nullable = false, unique = true)
    private String endpoint;

    @Column(nullable = false)
    private String p256dh;

    @Column(nullable = false)
    private String auth;

    private String device;
}
