package com.dayora.common.security.limit;

import com.dayora.common.exception.TooManyRequestsException;
import com.dayora.common.security.limit.RateLimiter.Decision;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Locks password checks after repeated failures (E29-02). Every attempt is counted before the password is checked, so
 * many attempts at the same moment can't slip through. A correct password starts the count again.
 */
@Component
public class LoginGuard {

    private final RateLimiter limiter;
    private final int perDevice;
    private final int perAccount;
    private final int perAddress;
    private final Duration window;

    public LoginGuard(RateLimiter limiter, @Value("${dayora.rate-limit.login-attempts:5}") int perDevice,
                      @Value("${dayora.rate-limit.login-attempts-per-account:30}") int perAccount,
                      @Value("${dayora.rate-limit.login-attempts-per-address:100}") int perAddress,
                      @Value("${dayora.rate-limit.lock-minutes:15}") int lockMinutes) {
        this.limiter = limiter;
        this.perDevice = perDevice;
        this.perAccount = perAccount;
        this.perAddress = perAddress;
        this.window = Duration.ofMinutes(lockMinutes);
    }

    /** Call before checking a password. The answer is the same whether or not the account exists. */
    public void attempt(String email, String address) {
        // one address trying many accounts; a correct login does not reset this count
        check(limiter.hit("login:address:" + address, perAddress, window));
        check(limiter.hit(deviceKey(email, address), perDevice, window));
        // many addresses trying one account; higher, so that a stranger can't easily lock someone out
        check(limiter.hit(accountKey(email), perAccount, window));
    }

    public void succeeded(String email, String address) {
        limiter.reset(deviceKey(email, address));
        limiter.reset(accountKey(email));
    }

    private static void check(Decision d) {
        if (!d.allowed()) {
            long minutes = (d.retryAfterSeconds() + 59) / 60;
            throw new TooManyRequestsException("TOO_MANY_ATTEMPTS", "Too many failed attempts. Try again in "
                    + minutes + (minutes == 1 ? " minute." : " minutes."), d.retryAfterSeconds());
        }
    }

    private static String deviceKey(String email, String address) {
        return "login:device:" + hash(email + "|" + address);
    }

    private static String accountKey(String email) {
        return "login:account:" + hash(email);
    }

    /** Email addresses are not stored in Redis in plain text. */
    private static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(s.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
