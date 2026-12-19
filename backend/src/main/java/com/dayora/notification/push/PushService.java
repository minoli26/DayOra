package com.dayora.notification.push;

import com.dayora.common.exception.BadRequestException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Registers devices and sends Web Push messages to them (E19-05). */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    /** The server posts to these addresses, so only the browser vendors' push services are accepted (SSRF). */
    private static final List<String> PUSH_HOSTS = List.of("fcm.googleapis.com", "android.googleapis.com",
            ".push.services.mozilla.com", ".notify.windows.com", ".push.apple.com");

    private final PushSubscriptionRepository subscriptions;
    private final PushGateway gateway;
    private final ObjectMapper json;

    public PushService(PushSubscriptionRepository subscriptions, PushGateway gateway, ObjectMapper json) {
        this.subscriptions = subscriptions;
        this.gateway = gateway;
        this.json = json;
    }

    public record SubscribeRequest(@NotBlank @Size(max = 700) String endpoint, @NotBlank @Size(max = 100) String p256dh,
                                   @NotBlank @Size(max = 40) String auth, @Size(max = 120) String device) {
    }

    /** A device belongs to whoever subscribed last, so a shared browser never shows another user's messages. */
    @Transactional
    public void subscribe(UUID userId, SubscribeRequest req) {
        if (!allowed(req.endpoint())) {
            throw new BadRequestException("BAD_PUSH_ENDPOINT", "This browser's push service is not supported.");
        }
        try {
            WebPushCrypto.decodePublic(WebPushCrypto.unb64(req.p256dh()));
            if (WebPushCrypto.unb64(req.auth()).length != 16) {
                throw new IllegalArgumentException("auth secret must be 16 bytes");
            }
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("BAD_PUSH_KEYS", "The browser sent invalid push keys.");
        }
        subscriptions.deleteEndpoint(req.endpoint());
        PushSubscription s = new PushSubscription();
        s.setUserId(userId);
        s.setEndpoint(req.endpoint());
        s.setP256dh(req.p256dh());
        s.setAuth(req.auth());
        s.setDevice(req.device());
        subscriptions.save(s);
    }

    @Transactional
    public void unsubscribe(UUID userId, String endpoint) {
        subscriptions.deleteOwn(userId, endpoint);
    }

    /** Sends to all of the user's devices; devices that are gone are removed. Returns how many accepted it. */
    public int send(UUID userId, Map<String, Object> message, boolean urgent) {
        List<PushSubscription> devices = subscriptions.findByUserId(userId);
        if (devices.isEmpty()) {
            return 0;
        }
        byte[] payload;
        try {
            payload = json.writeValueAsBytes(message);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        int sent = 0;
        for (PushSubscription s : devices) {
            try {
                int status = gateway.send(s, payload, urgent);
                if (status == 404 || status == 410) {
                    subscriptions.delete(s);
                } else if (status >= 300) {
                    log.warn("Push service answered {} for subscription {}", status, s.getId());
                } else {
                    sent++;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return sent;
            } catch (IOException | RuntimeException e) {
                log.warn("Push to subscription {} failed: {}", s.getId(), e.toString());
            }
        }
        return sent;
    }

    static boolean allowed(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            return "https".equals(uri.getScheme()) && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && PUSH_HOSTS.stream().anyMatch(h -> h.startsWith(".") ? host.endsWith(h) : host.equals(h));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
