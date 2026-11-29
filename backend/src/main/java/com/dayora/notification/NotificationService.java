package com.dayora.notification;

import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Creates and reads in-app notifications. */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final AppClock clock;

    public NotificationService(NotificationRepository notifications, AppClock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    public record NotificationDto(UUID id, String type, Notification.Severity severity, String title,
                                  String message, String link, boolean read, Instant createdAt) {
    }

    @Transactional
    public NotificationDto notify(UUID userId, String type, Notification.Severity severity, String title,
                                  String message, String link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setSeverity(severity);
        n.setTitle(title);
        n.setMessage(message);
        n.setLink(link);
        return toDto(notifications.save(n));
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
                n.getLink(), n.getReadAt() != null, n.getCreatedAt());
    }
}
