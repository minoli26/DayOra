package com.dayora.notification;

import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.prefs.NotificationPreferenceService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Creates and reads in-app notifications. Types the user switched off are not created. Every new notification
 * publishes {@link NotificationCreatedEvent}, from which push, email and live updates are delivered.
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final NotificationPreferenceService preferences;
    private final ApplicationEventPublisher events;
    private final AppClock clock;

    public NotificationService(NotificationRepository notifications, NotificationPreferenceService preferences,
                               ApplicationEventPublisher events, AppClock clock) {
        this.notifications = notifications;
        this.preferences = preferences;
        this.events = events;
        this.clock = clock;
    }

    public record NotificationDto(UUID id, String type, Notification.Severity severity, String title,
                                  String message, String link, boolean read, Instant createdAt,
                                  String sourceType, UUID sourceId) {
    }

    @Transactional
    public NotificationDto notify(UUID userId, String type, Notification.Severity severity, String title,
                                  String message, String link) {
        return notify(userId, type, severity, title, message, link, null, null);
    }

    /**
     * @param sourceType REMINDER or ALARM when the notification can be snoozed
     * @return the notification; its id is null when the user switched this type off
     */
    @Transactional
    public NotificationDto notify(UUID userId, String type, Notification.Severity severity, String title,
                                  String message, String link, String sourceType, UUID sourceId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setSeverity(severity);
        n.setTitle(cut(title, 120));
        n.setMessage(cut(message, 500));
        n.setLink(link);
        n.setSourceType(sourceType);
        n.setSourceId(sourceId);
        if (!preferences.setting(userId, type).enabled()) {
            return toDto(n);
        }
        NotificationDto dto = toDto(notifications.save(n));
        events.publishEvent(new NotificationCreatedEvent(userId, dto));
        return dto;
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(UUID userId, boolean unreadOnly, int limit) {
        var page = PageRequest.of(0, Math.min(Math.max(limit, 1), 100));
        var list = unreadOnly
                ? notifications.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId, page)
                : notifications.findByUserIdOrderByCreatedAtDesc(userId, page);
        return list.stream().map(NotificationService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(UUID userId, UUID id) {
        Notification n = notifications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Notification"));
        if (n.getReadAt() == null) {
            n.setReadAt(clock.now());
        }
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notifications.markAllRead(userId, clock.now());
    }

    private static NotificationDto toDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getSeverity(), n.getTitle(), n.getMessage(),
                n.getLink(), n.getReadAt() != null, n.getCreatedAt(), n.getSourceType(), n.getSourceId());
    }
}
