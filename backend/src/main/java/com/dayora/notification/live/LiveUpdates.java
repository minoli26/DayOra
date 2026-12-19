package com.dayora.notification.live;

import com.dayora.common.time.AppClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/** Pushes small "something changed" messages to a user's open tabs over STOMP (E19-07). */
@Component
public class LiveUpdates {

    private static final Logger log = LoggerFactory.getLogger(LiveUpdates.class);
    public static final String DESTINATION = "/queue/updates";

    private final SimpMessagingTemplate messaging;
    private final AppClock clock;

    public LiveUpdates(SimpMessagingTemplate messaging, AppClock clock) {
        this.messaging = messaging;
        this.clock = clock;
    }

    public record LiveMessage(String type, Object payload, Instant at) {
    }

    /** Best effort: a failed push never breaks the action that caused it. */
    public void publish(UUID userId, String type, Object payload) {
        try {
            messaging.convertAndSendToUser(userId.toString(), DESTINATION, new LiveMessage(type, payload, clock.now()));
        } catch (RuntimeException e) {
            log.warn("Live update {} for user {} failed: {}", type, userId, e.toString());
        }
    }
}
