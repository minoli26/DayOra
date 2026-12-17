package com.dayora.work.time.service;

import com.dayora.common.spi.WorkloadSource;
import com.dayora.common.spi.WorkloadSource.Category;
import com.dayora.common.time.AppClock;
import com.dayora.work.time.domain.WorkloadSettings;
import com.dayora.work.time.repository.WorkloadSettingsRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * E16-05: adds up every {@link WorkloadSource} (classes, study, work, personal) for a week and compares the total
 * with the user's weekly limit. Areas whose epic is not installed simply count as zero.
 */
@Service
public class WorkloadService {

    public static final int HISTORY_WEEKS = 8;

    private final List<WorkloadSource> sources;
    private final WorkloadSettingsRepository settings;
    private final AppClock clock;

    public WorkloadService(List<WorkloadSource> sources, WorkloadSettingsRepository settings, AppClock clock) {
        this.sources = sources;
        this.settings = settings;
        this.clock = clock;
    }

    public record SettingsRequest(@Min(5) @Max(120) int weeklyLimitHours) {
    }

    public record SettingsDto(int weeklyLimitHours) {
    }

    public record DayDto(LocalDate date, Map<Category, Long> minutes, long totalMinutes) {
    }

    public record WeekDto(LocalDate weekStart, long totalMinutes, Map<Category, Long> categories) {
    }

    public record WorkloadDto(LocalDate weekStart, LocalDate weekEnd, int limitHours, long totalMinutes, int percent,
                              boolean overloaded, Map<Category, Long> categories, List<DayDto> days,
                              List<WeekDto> history) {
    }

    @Transactional(readOnly = true)
    public WorkloadDto week(UUID userId, LocalDate anyDay) {
        LocalDate monday = (anyDay == null ? clock.today() : anyDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int limit = limitHours(userId);
        List<DayDto> days = new ArrayList<>();
        Map<Category, Long> totals = empty();
        for (int i = 0; i < 7; i++) {
            LocalDate d = monday.plusDays(i);
            Map<Category, Long> m = minutes(userId, d, d);
            m.forEach((k, v) -> totals.merge(k, v, Long::sum));
            days.add(new DayDto(d, m, sum(m)));
        }
        List<WeekDto> history = new ArrayList<>();
        for (int w = HISTORY_WEEKS - 1; w >= 1; w--) {
            LocalDate start = monday.minusWeeks(w);
            Map<Category, Long> m = minutes(userId, start, start.plusDays(6));
            history.add(new WeekDto(start, sum(m), m));
        }
        history.add(new WeekDto(monday, sum(totals), totals));
        long total = sum(totals);
        int percent = ShiftMath.percentOfLimit(total, limit);
        return new WorkloadDto(monday, monday.plusDays(6), limit, total, percent, total > limit * 60L, totals, days, history);
    }

    @Transactional(readOnly = true)
    public int limitHours(UUID userId) {
        return settings.findByUserId(userId).map(WorkloadSettings::getWeeklyLimitHours)
                .orElse(WorkloadSettings.DEFAULT_LIMIT_HOURS);
    }

    @Transactional
    public SettingsDto updateSettings(UUID userId, SettingsRequest req) {
        WorkloadSettings s = settings.findByUserId(userId).orElseGet(() -> {
            WorkloadSettings n = new WorkloadSettings();
            n.setUserId(userId);
            return n;
        });
        s.setWeeklyLimitHours(req.weeklyLimitHours());
        settings.save(s);
        return new SettingsDto(s.getWeeklyLimitHours());
    }

    private Map<Category, Long> minutes(UUID userId, LocalDate from, LocalDate to) {
        Map<Category, Long> m = empty();
        for (WorkloadSource s : sources) {
            m.merge(s.category(), Math.max(0, s.minutes(userId, from, to)), Long::sum);
        }
        return m;
    }

    private static Map<Category, Long> empty() {
        Map<Category, Long> m = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            m.put(c, 0L);
        }
        return m;
    }

    private static long sum(Map<Category, Long> m) {
        return m.values().stream().mapToLong(Long::longValue).sum();
    }
}
