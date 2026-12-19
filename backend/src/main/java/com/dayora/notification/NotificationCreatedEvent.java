package com.dayora.notification;

import com.dayora.notification.NotificationService.NotificationDto;

import java.util.UUID;

/** A notification was stored; the delivery listener sends it over live updates, push and email. */
public record NotificationCreatedEvent(UUID userId, NotificationDto notification) {
}
