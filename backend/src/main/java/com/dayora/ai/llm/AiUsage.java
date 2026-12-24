package com.dayora.ai.llm;

import com.dayora.common.time.AppClock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * E27-06 AI cost control shared by every AI feature: a daily request limit per user and a cache of answers to the
 * exact same request. Counting is one upsert, so parallel requests cannot pass the limit together by much.
 */
@Component
public class AiUsage {

    private final JdbcTemplate jdbc;
    private final AppClock clock;
    private final int dailyLimit;
    private final Duration cacheFor;

    public AiUsage(JdbcTemplate jdbc, AppClock clock, @Value("${dayora.ai.daily-limit:60}") int dailyLimit,
                   @Value("${dayora.ai.cache-hours:24}") int cacheHours) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.dailyLimit = Math.max(1, dailyLimit);
        this.cacheFor = Duration.ofHours(Math.max(0, cacheHours));
    }

    public record Today(int used, int limit, int cached) {
        public int left() {
            return Math.max(0, limit - used);
        }
    }

    public Today today(UUID userId) {
        List<int[]> r = jdbc.query("select requests, cached from ai_usage where user_id = ? and day = ?",
                (rs, i) -> new int[]{rs.getInt(1), rs.getInt(2)}, userId, Date.valueOf(clock.today()));
        return r.isEmpty() ? new Today(0, dailyLimit, 0) : new Today(r.get(0)[0], dailyLimit, r.get(0)[1]);
    }

    /** Takes one request from today's allowance; false when it is used up. */
    public boolean tryAcquire(UUID userId) {
        List<Integer> used = jdbc.queryForList("""
                insert into ai_usage (user_id, day, requests) values (?, ?, 1)
                on conflict (user_id, day) do update set requests = ai_usage.requests + 1
                where ai_usage.requests < ?
                returning requests""", Integer.class, userId, Date.valueOf(clock.today()), dailyLimit);
        return !used.isEmpty();
    }

    public Optional<String> cached(UUID userId, String key) {
        return cached(userId, key, Optional::of);
    }

    /** @param check turns the saved reply into the answer, or into nothing when it must not be used any more */
    public Optional<String> cached(UUID userId, String key, Function<String, Optional<String>> check) {
        if (cacheFor.isZero()) {
            return Optional.empty();
        }
        List<String> r = jdbc.queryForList("select reply from ai_cache where key = ? and user_id = ? and expires_at > ?",
                String.class, key, userId, Timestamp.from(clock.now()));
        Optional<String> answer = r.isEmpty() ? Optional.empty() : check.apply(r.get(0));
        if (answer.isEmpty()) {
            return answer;
        }
        jdbc.update("""
                insert into ai_usage (user_id, day, cached) values (?, ?, 1)
                on conflict (user_id, day) do update set cached = ai_usage.cached + 1""",
                userId, Date.valueOf(clock.today()));
        return answer;
    }

    public void store(UUID userId, String key, String reply) {
        if (cacheFor.isZero()) {
            return;
        }
        jdbc.update("""
                insert into ai_cache (key, user_id, reply, expires_at) values (?, ?, ?, ?)
                on conflict (key) do update set reply = excluded.reply, expires_at = excluded.expires_at""",
                key, userId, reply, Timestamp.from(clock.now().plus(cacheFor)));
    }

    public int purgeExpired() {
        return jdbc.update("delete from ai_cache where expires_at < ?", Timestamp.from(clock.now()));
    }

    public static String key(UUID userId, String... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(userId.toString().getBytes(StandardCharsets.UTF_8));
            for (String p : parts) {
                md.update((byte) 0);
                md.update((p == null ? "" : p).getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
