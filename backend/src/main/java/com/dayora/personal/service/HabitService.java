package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.personal.domain.Habit;
import com.dayora.personal.domain.HabitCheckin;
import com.dayora.personal.repository.HabitCheckinRepository;
import com.dayora.personal.repository.HabitRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** E17-04: habits with daily check-ins and current / best streaks. */
@Service
public class HabitService {

    /** Check-ins sent to the 12-week grid (plus the current week). */
    static final int GRID_DAYS = 91;
    /** How far back a missed check-in can still be added. */
    static final int BACKFILL_DAYS = 7;

    private final HabitRepository habits;
    private final HabitCheckinRepository checkins;
    private final AppClock clock;

    public HabitService(HabitRepository habits, HabitCheckinRepository checkins, AppClock clock) {
        this.habits = habits;
        this.checkins = checkins;
        this.clock = clock;
    }

    public record HabitRequest(@NotBlank @Size(max = 80) String name,
                               @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String color,
                               @Min(1) @Max(7) Integer targetPerWeek) {
    }

    public record CheckRequest(@NotNull LocalDate date, boolean done) {
    }

    public record HabitDto(UUID id, String name, String color, int targetPerWeek, int currentStreak, int bestStreak,
                           boolean doneToday, int thisWeek, List<LocalDate> checkins, boolean archived) {
    }

    @Transactional(readOnly = true)
    public List<HabitDto> list(UUID userId) {
        List<Habit> list = habits.findByUserIdAndArchivedFalseOrderByCreatedAtAsc(userId);
        Map<UUID, List<LocalDate>> dates = list.isEmpty() ? Map.of()
                : checkins.findByHabitIdInOrderByDateAsc(list.stream().map(Habit::getId).toList()).stream()
                .collect(Collectors.groupingBy(HabitCheckin::getHabitId, Collectors.mapping(HabitCheckin::getDate, Collectors.toList())));
        LocalDate today = clock.today();
        return list.stream().map(h -> dto(h, dates.getOrDefault(h.getId(), List.of()), today)).toList();
    }

    @Transactional
    public HabitDto create(UUID userId, HabitRequest req) {
        Habit h = new Habit();
        h.setUserId(userId);
        apply(h, req);
        return dto(habits.save(h), List.of(), clock.today());
    }

    @Transactional
    public HabitDto update(UUID userId, UUID id, HabitRequest req) {
        Habit h = require(userId, id);
        apply(h, req);
        return one(userId, h);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        habits.delete(require(userId, id));
    }

    @Transactional
    public HabitDto check(UUID userId, UUID id, CheckRequest req) {
        Habit h = require(userId, id);
        LocalDate today = clock.today();
        if (req.date().isAfter(today)) {
            throw new BadRequestException("FUTURE_CHECKIN", "You cannot check in for a day that has not happened yet.");
        }
        if (req.date().isBefore(today.minusDays(BACKFILL_DAYS))) {
            throw new BadRequestException("TOO_OLD", "Missed check-ins can be added for the last 7 days only.");
        }
        var existing = checkins.findByHabitIdAndDate(id, req.date());
        if (req.done() && existing.isEmpty()) {
            HabitCheckin c = new HabitCheckin();
            c.setUserId(userId);
            c.setHabitId(id);
            c.setDate(req.date());
            checkins.saveAndFlush(c);
        } else if (!req.done()) {
            existing.ifPresent(c -> {
                checkins.delete(c);
                checkins.flush();
            });
        }
        return one(userId, h);
    }

    private HabitDto one(UUID userId, Habit h) {
        List<LocalDate> dates = checkins.findByHabitIdInOrderByDateAsc(List.of(h.getId())).stream().map(HabitCheckin::getDate).toList();
        return dto(h, dates, clock.today());
    }

    private void apply(Habit h, HabitRequest req) {
        h.setName(req.name().trim());
        h.setColor(req.color() == null ? "#10b981" : req.color().toLowerCase(Locale.ROOT));
        h.setTargetPerWeek((short) (req.targetPerWeek() == null ? 7 : req.targetPerWeek()));
    }

    private Habit require(UUID userId, UUID id) {
        return habits.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Habit"));
    }

    private static HabitDto dto(Habit h, List<LocalDate> dates, LocalDate today) {
        PersonalMath.Streaks s = PersonalMath.streaks(dates, today);
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int week = (int) dates.stream().filter(d -> !d.isBefore(monday) && !d.isAfter(today)).count();
        List<LocalDate> grid = dates.stream().filter(d -> !d.isBefore(today.minusDays(GRID_DAYS))).toList();
        return new HabitDto(h.getId(), h.getName(), h.getColor(), h.getTargetPerWeek(), s.current(), s.best(),
                dates.contains(today), week, grid, h.isArchived());
    }
}
