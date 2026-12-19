package com.dayora.notification.push;

import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * The server's VAPID identity (RFC 8292). Keys come from {@code VAPID_PUBLIC_KEY}/{@code VAPID_PRIVATE_KEY}; without
 * them a pair is generated once and kept in the database, so local setups work without any configuration.
 */
@Component
public class VapidKeys {

    private final JdbcTemplate jdbc;
    private final String configuredPublic;
    private final String configuredPrivate;
    private final String subject;
    private volatile Pair cached;

    private record Pair(String publicKey, ECPrivateKey privateKey) {
    }

    public VapidKeys(JdbcTemplate jdbc, @Value("${dayora.push.vapid-public-key:}") String configuredPublic,
                     @Value("${dayora.push.vapid-private-key:}") String configuredPrivate,
                     @Value("${dayora.push.subject:mailto:admin@dayora.local}") String subject) {
        this.jdbc = jdbc;
        this.configuredPublic = configuredPublic;
        this.configuredPrivate = configuredPrivate;
        this.subject = subject;
    }

    /** Base64url public key the browser needs to subscribe. */
    public String publicKey() {
        return pair().publicKey();
    }

    /** Authorization header for one push service; valid for 12 hours. */
    public String authorization(String endpoint, Instant now) {
        URI uri = URI.create(endpoint);
        String audience = uri.getScheme() + "://" + uri.getAuthority();
        String jwt = Jwts.builder().audience().single(audience).expiration(Date.from(now.plus(Duration.ofHours(12))))
                .subject(subject).signWith(pair().privateKey(), Jwts.SIG.ES256).compact();
        return "vapid t=" + jwt + ", k=" + publicKey();
    }

    private Pair pair() {
        Pair p = cached;
        if (p == null) {
            p = load();
            cached = p;
        }
        return p;
    }

    private Pair load() {
        if (!configuredPublic.isBlank() && !configuredPrivate.isBlank()) {
            return new Pair(configuredPublic.trim(),
                    WebPushCrypto.decodePrivate(WebPushCrypto.unb64(configuredPrivate.trim())));
        }
        KeyPair k = WebPushCrypto.newKeyPair();
        // several instances may start together: the first insert wins and everyone reads the same row
        jdbc.update("insert into push_server_keys (id, public_key, private_key) values (1, ?, ?) on conflict do nothing",
                WebPushCrypto.b64(WebPushCrypto.encodePublic((ECPublicKey) k.getPublic())),
                WebPushCrypto.b64(WebPushCrypto.encodePrivate((ECPrivateKey) k.getPrivate())));
        return jdbc.queryForObject("select public_key, private_key from push_server_keys where id = 1",
                (rs, i) -> new Pair(rs.getString(1), WebPushCrypto.decodePrivate(WebPushCrypto.unb64(rs.getString(2)))));
    }
}
