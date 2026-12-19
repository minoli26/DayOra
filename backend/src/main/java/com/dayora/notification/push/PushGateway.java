package com.dayora.notification.push;

import com.dayora.common.time.AppClock;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Sends one encrypted message to a browser vendor's push service. */
@Component
public class PushGateway {

    private final VapidKeys vapid;
    private final AppClock clock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public PushGateway(VapidKeys vapid, AppClock clock) {
        this.vapid = vapid;
        this.clock = clock;
    }

    /** @return the HTTP status; 404 and 410 mean the subscription no longer exists */
    public int send(PushSubscription s, byte[] payload, boolean urgent) throws IOException, InterruptedException {
        byte[] body = WebPushCrypto.encrypt(payload, WebPushCrypto.unb64(s.getP256dh()),
                WebPushCrypto.unb64(s.getAuth()));
        HttpRequest req = HttpRequest.newBuilder(URI.create(s.getEndpoint())).timeout(Duration.ofSeconds(10))
                .header("Authorization", vapid.authorization(s.getEndpoint(), clock.now()))
                .header("Content-Encoding", "aes128gcm").header("Content-Type", "application/octet-stream")
                .header("TTL", urgent ? "600" : "14400").header("Urgency", urgent ? "high" : "normal")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        return http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
