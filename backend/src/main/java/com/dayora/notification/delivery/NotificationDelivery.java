package com.dayora.notification.delivery;

import com.dayora.auth.UserDirectory;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationCreatedEvent;
import com.dayora.notification.NotificationService.NotificationDto;
import com.dayora.notification.live.LiveUpdates;
import com.dayora.notification.prefs.NotificationPreferenceService;
import com.dayora.notification.prefs.NotificationPreferenceService.Channels;
import com.dayora.notification.push.PushService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sends a stored notification to the user's open tabs, devices and inbox, after commit and off the request thread.
 * During quiet hours nothing buzzes: the notification waits in the centre. Only urgent alarms go through (E19-06).
 */
@Component
public class NotificationDelivery {

    private final NotificationPreferenceService preferences;
    private final PushService push;
    private final NotificationMailer mailer;
    private final LiveUpdates live;
    private final UserDirectory users;
    private final AppClock clock;

    public NotificationDelivery(NotificationPreferenceService preferences, PushService push, NotificationMailer mailer,
                                LiveUpdates live, UserDirectory users, AppClock clock) {
        this.preferences = preferences;
        this.push = push;
        this.mailer = mailer;
        this.live = live;
        this.users = users;
        this.clock = clock;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onCreated(NotificationCreatedEvent event) {
        deliver(event.userId(), event.notification());
    }

    void deliver(UUID userId, NotificationDto n) {
        live.publish(userId, "NOTIFICATION", n);
        boolean urgent = "ALARM".equals(n.type()) && n.severity() == Notification.Severity.CRITICAL;
        if (!urgent && preferences.quietHours(userId).covers(clock.zonedNow().toLocalTime())) {
            return;
        }
        Channels channels = preferences.setting(userId, n.type());
        if (channels.push()) {
            push.send(userId, message(n, urgent), urgent);
        }
        if (channels.email()) {
            users.summaries(List.of(userId)).values().forEach(u ->
                    mailer.send(u.email(), n.title(), "Hi " + u.name() + ",\n\n" + n.title() + "\n" + n.message(), n.link()));
        }
    }

    private static Map<String, Object> message(NotificationDto n, boolean urgent) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", n.id());
        m.put("type", n.type());
        m.put("title", n.title());
        m.put("body", n.message());
        m.put("link", n.link() == null ? "/notifications" : n.link());
        m.put("urgent", urgent);
        return m;
    }
}
