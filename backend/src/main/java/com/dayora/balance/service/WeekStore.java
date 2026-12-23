package com.dayora.balance.service;

import com.dayora.balance.math.Dimension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The stored weekly history (E26-03). An upsert, so the weekly job and a page view never clash. */
@Component
public class WeekStore {

    private final JdbcTemplate jdbc;

    public WeekStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record StoredWeek(LocalDate weekStart, Map<Dimension, Integer> dimensions, Integer score, String details,
                             Instant computedAt) {
    }

    public void save(UUID userId, LocalDate weekStart, Map<Dimension, Integer> dims, Integer score, String details,
                     Instant at) {
        jdbc.update("""
                insert into life_balance_scores (user_id, week_start, financial, productivity, learning, wellbeing,
                                                 score, details, computed_at)
                values (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)
                on conflict (user_id, week_start) do update set financial = excluded.financial,
                    productivity = excluded.productivity, learning = excluded.learning, wellbeing = excluded.wellbeing,
                    score = excluded.score, details = excluded.details, computed_at = excluded.computed_at,
                    updated_at = now()""",
                userId, Date.valueOf(weekStart), dims.get(Dimension.FINANCIAL), dims.get(Dimension.PRODUCTIVITY),
                dims.get(Dimension.LEARNING), dims.get(Dimension.WELLBEING), score, details, Timestamp.from(at));
    }

    /** Stored weeks from {@code from} on, oldest first. */
    public List<StoredWeek> since(UUID userId, LocalDate from) {
        return jdbc.query("""
                select week_start, financial, productivity, learning, wellbeing, score, details::text, computed_at
                from life_balance_scores where user_id = ? and week_start >= ? order by week_start""", (rs, i) -> {
            Map<Dimension, Integer> d = new EnumMap<>(Dimension.class);
            d.put(Dimension.FINANCIAL, (Integer) rs.getObject("financial"));
            d.put(Dimension.PRODUCTIVITY, (Integer) rs.getObject("productivity"));
            d.put(Dimension.LEARNING, (Integer) rs.getObject("learning"));
            d.put(Dimension.WELLBEING, (Integer) rs.getObject("wellbeing"));
            return new StoredWeek(rs.getDate("week_start").toLocalDate(), d, (Integer) rs.getObject("score"),
                    rs.getString("details"), rs.getTimestamp("computed_at").toInstant());
        }, userId, Date.valueOf(from));
    }
}
