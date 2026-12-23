package com.dayora.balance.service;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.domain.UserProfile;
import com.dayora.balance.math.WeekInputs;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.service.CalendarService;
import com.dayora.common.time.AppClock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Reads one week of a user's data for the Life Balance Score (E26-01). Read-only SQL over the other modules' tables
 * plus the unified calendar, always filtered by the user. The week ends on Sunday, or yesterday for the current week.
 */
@Component
public class BalanceInputs {

    static final int REST_MINUTES = 120;
    static final int LATE_MINUTES = 15;
    static final LocalTime DEFAULT_BED = LocalTime.of(23, 0);
    static final LocalTime DEFAULT_WAKE = LocalTime.of(6, 0);

    private final JdbcTemplate jdbc;
    private final CalendarService calendar;
    private final UserDirectory users;
    private final AppClock clock;

    public BalanceInputs(JdbcTemplate jdbc, CalendarService calendar, UserDirectory users, AppClock clock) {
        this.jdbc = jdbc;
        this.calendar = calendar;
        this.users = users;
        this.clock = clock;
    }

    /** @param weekStart a Monday */
    public WeekInputs week(UUID userId, LocalDate weekStart) {
        LocalDate end = weekStart.plusDays(7);
        if (end.isAfter(clock.today())) {
            end = clock.today();
        }
        int days = (int) Math.max(0, ChronoUnit.DAYS.between(weekStart, end));
        if (days == 0) {
            return new WeekInputs(weekStart, 0, List.of(), List.of(), 0, 0, List.of(), 0, 0, null, 0, 0, List.of(), 0, 0, 0);
        }
        ZoneId zone = clock.zone();
        Timestamp from = Timestamp.from(clock.startOfDay(weekStart));
        Timestamp to = Timestamp.from(clock.startOfDay(end));

        // ---------- financial
        List<WeekInputs.BudgetUse> budgets = new ArrayList<>();
        int finalDays = days;
        jdbc.query("""
                select b.category_id, b.period, b.amount, coalesce(c.name, 'Overall') as name
                from budgets b left join categories c on c.id = b.category_id
                where b.user_id = ? and b.active""", rs -> {
            UUID cat = rs.getObject("category_id", UUID.class);
            double amount = rs.getDouble("amount");
            double limit = "WEEKLY".equals(rs.getString("period")) ? amount * finalDays / 7.0
                    : amount * finalDays / weekStart.lengthOfMonth();
            Double spent = cat == null
                    ? jdbc.queryForObject("""
                        select coalesce(sum(amount), 0) from transactions
                        where user_id = ? and type = 'EXPENSE' and occurred_at >= ? and occurred_at < ?""",
                    Double.class, userId, from, to)
                    : jdbc.queryForObject("""
                        select coalesce(sum(t.amount), 0) from transactions t left join categories c on c.id = t.category_id
                        where t.user_id = ? and t.type = 'EXPENSE' and t.occurred_at >= ? and t.occurred_at < ?
                          and (t.category_id = ? or c.parent_id = ?)""",
                    Double.class, userId, from, to, cat, cat);
            budgets.add(new WeekInputs.BudgetUse(rs.getString("name"), round(limit), spent == null ? 0 : spent));
        }, userId);

        LocalDate last = end.minusDays(1);
        List<WeekInputs.GoalPace> goals = jdbc.query("""
                select name, target_amount, start_date, deadline, saved from (
                    select g.name, g.target_amount, g.deadline, g.achieved_at, g.user_id,
                           least(g.start_date, (select min(c.occurred_on) from goal_contributions c
                                                where c.goal_id = g.id)) as start_date,
                           (select coalesce(sum(c.amount), 0) from goal_contributions c
                            where c.goal_id = g.id and c.occurred_on <= ?) as saved
                    from savings_goals g) g
                where g.user_id = ? and g.start_date <= ? and g.deadline >= ?
                  and (g.achieved_at is null or g.achieved_at >= ?)""", (rs, i) -> {
            LocalDate s = rs.getDate("start_date").toLocalDate();
            LocalDate d = rs.getDate("deadline").toLocalDate();
            double share = d.isAfter(s) ? Math.min(1, (double) ChronoUnit.DAYS.between(s, last) / ChronoUnit.DAYS.between(s, d)) : 1;
            return new WeekInputs.GoalPace(rs.getString("name"), rs.getDouble("saved"),
                    round(rs.getDouble("target_amount") * Math.max(0, share)));
        }, Date.valueOf(last), userId, Date.valueOf(last), Date.valueOf(weekStart), from);

        // ---------- productivity: due in the counted days; on time = done at or before the due time
        List<String> late = new ArrayList<>();
        int[] due = new int[2];
        jdbc.query("""
                select title, (completed_at is not null and completed_at <= due_at) as on_time from work_tasks
                where user_id = ? and parent_id is null and due_at >= ? and due_at < ?
                union all
                select title, (submitted_at is not null and submitted_at <= due_at) from assignments
                where user_id = ? and due_at >= ? and due_at < ?
                union all
                select title, (done and completed_at is not null
                               and completed_at < ((due_date + 1)::timestamp at time zone ?)) from personal_tasks
                where user_id = ? and due_date >= ? and due_date < ?""", rs -> {
            due[0]++;
            if (rs.getBoolean("on_time")) {
                due[1]++;
            } else if (late.size() < 3) {
                late.add(rs.getString("title"));
            }
        }, userId, from, to, userId, from, to, zone.getId(), userId, Date.valueOf(weekStart),
                Date.valueOf(end));

        // ---------- learning
        Integer planned = jdbc.queryForObject("""
                select coalesce(sum(planned_minutes), 0) from study_sessions
                where user_id = ? and planned_start >= ? and planned_start < ?""", Integer.class, userId, from, to);
        List<Instant[]> studyLogs = new ArrayList<>();
        int[] studied = new int[1];
        jdbc.query("""
                select started_at, duration_minutes from study_logs
                where user_id = ? and started_at >= ? and started_at < ?""", rs -> {
            Instant s = rs.getTimestamp("started_at").toInstant();
            int m = rs.getInt("duration_minutes");
            studied[0] += m;
            studyLogs.add(new Instant[]{s, s.plus(Duration.ofMinutes(m))});
        }, userId, from, to);
        Object[] quiz = jdbc.queryForObject("""
                select avg(score), count(*) from quiz_attempts
                where user_id = ? and completed_at >= ? and completed_at < ?""",
                (rs, i) -> new Object[]{rs.getObject(1) == null ? null : rs.getDouble(1), rs.getInt(2)}, userId, from, to);

        // ---------- well-being
        UserProfile profile = users.profile(userId).orElse(null);
        LocalTime bed = profile != null && profile.getSleepStart() != null ? profile.getSleepStart() : DEFAULT_BED;
        LocalTime wake = profile != null && profile.getSleepEnd() != null ? profile.getSleepEnd() : DEFAULT_WAKE;
        List<Instant[]> busy = new ArrayList<>();
        for (CalendarItem c : calendar.events(userId, weekStart.minusDays(1), end, false)) {
            if (c.blocking() && !c.allDay() && c.end() != null && c.end().isAfter(c.start())) {
                busy.add(new Instant[]{c.start(), c.end()});
            }
        }
        List<LocalDate> lateNights = new ArrayList<>();
        int restDays = 0;
        for (LocalDate d = weekStart; d.isBefore(end); d = d.plusDays(1)) {
            Instant nightStart = d.atTime(bed).atZone(zone).toInstant();
            Instant nightEnd = (bed.isAfter(wake) ? d.plusDays(1) : d).atTime(wake).atZone(zone).toInstant();
            long lateMinutes = Math.max(overlap(busy, nightStart, nightEnd), overlap(studyLogs, nightStart, nightEnd));
            if (lateMinutes >= LATE_MINUTES && nightEnd.isBefore(clock.now())) {
                lateNights.add(d);
            }
            Instant dayStart = d.atTime(wake).atZone(zone).toInstant();
            Instant dayEnd = nightStart.isAfter(dayStart) ? nightStart : d.plusDays(1).atTime(bed).atZone(zone).toInstant();
            long free = Duration.between(dayStart, dayEnd).toMinutes() - overlap(busy, dayStart, dayEnd);
            if (free >= REST_MINUTES) {
                restDays++;
            }
        }
        int[] habits = new int[2];
        jdbc.query("""
                select h.target_per_week,
                       (select count(*) from habit_checkins c where c.habit_id = h.id and c.date >= ? and c.date < ?) as done
                from habits h where h.user_id = ? and not h.archived
                  and least(h.created_at, (select min(c.date) from habit_checkins c where c.habit_id = h.id)
                                          ::timestamp at time zone ?) < ?""", rs -> {
            int target = (int) Math.round(rs.getInt("target_per_week") * finalDays / 7.0);
            habits[0] += Math.min(target, rs.getInt("done"));
            habits[1] += target;
        }, Date.valueOf(weekStart), Date.valueOf(end), userId, clock.zone().getId(), to);

        return new WeekInputs(weekStart, days, budgets, goals, due[0], due[1], late, planned == null ? 0 : planned,
                studied[0], (Double) quiz[0], (Integer) quiz[1], lateNights.size(), lateNights, restDays, habits[0],
                habits[1]);
    }

    /** Minutes of [from, to) covered by the intervals; overlapping intervals are counted once. */
    /** Monday of the first week with any data: the sign-up week, or earlier when older transactions were imported. */
    public LocalDate firstWeek(UUID userId) {
        Timestamp first = jdbc.queryForObject("""
                select least(u.created_at, (select min(occurred_at) from transactions t where t.user_id = u.id))
                from users u where u.id = ?""", Timestamp.class, userId);
        LocalDate d = first == null ? clock.today() : first.toInstant().atZone(clock.zone()).toLocalDate();
        return d.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
    }

    static long overlap(List<Instant[]> intervals, Instant from, Instant to) {
        List<Instant[]> clipped = intervals.stream()
                .filter(i -> i[0].isBefore(to) && i[1].isAfter(from))
                .map(i -> new Instant[]{i[0].isBefore(from) ? from : i[0], i[1].isAfter(to) ? to : i[1]})
                .sorted(Comparator.comparing(i -> i[0])).toList();
        long total = 0;
        Instant cursor = from;
        for (Instant[] i : clipped) {
            Instant s = i[0].isBefore(cursor) ? cursor : i[0];
            if (i[1].isAfter(s)) {
                total += Duration.between(s, i[1]).toMinutes();
                cursor = i[1];
            }
        }
        return total;
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
