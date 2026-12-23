package com.dayora.timemoney.service;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.savings.service.SavingsService;
import com.dayora.finance.savings.service.SavingsService.ContributionRequest;
import com.dayora.finance.savings.service.SavingsService.GoalDto;
import com.dayora.finance.savings.service.SavingsService.GoalRequest;
import com.dayora.timemoney.math.BusynessScore;
import com.dayora.timemoney.math.Correlation;
import com.dayora.timemoney.math.DayLoad;
import com.dayora.timemoney.math.HeavyWeek;
import com.dayora.timemoney.math.SpendingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Time-money analysis of a user (E25): busyness per day, its correlation with spending per category, the weekly
 * spending model with its hold-out evaluation, the coming weeks with a heavy-week warning, and the one-tap reserve.
 */
@Service
public class TimeMoneyService {

    static final int HISTORY_DAYS = 120;
    static final int WEEKS_AHEAD = 3;
    /** Busy day for the busy-versus-calm comparison. */
    static final int BUSY_DAY = 50;
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private final BusynessCalendar busyness;
    private final SpendingHistory spending;
    private final SavingsService savings;
    private final AppClock clock;
    private final double minExtra;

    public TimeMoneyService(BusynessCalendar busyness, SpendingHistory spending, SavingsService savings,
                            AppClock clock, @Value("${dayora.time-money.min-extra:300}") double minExtra) {
        this.busyness = busyness;
        this.spending = spending;
        this.savings = savings;
        this.clock = clock;
        this.minExtra = minExtra;
    }

    // ------------------------------------------------------------------ DTOs

    public record DayDto(LocalDate date, int busyness, BusynessScore.Parts parts, DayLoad load) {
    }

    public record WeekDto(LocalDate weekStart, double busyness, BigDecimal spending, BigDecimal predicted,
                          boolean future, boolean heavy) {
    }

    public record CorrelationDto(UUID categoryId, String category, String parent, Correlation.Result result,
                                 BigDecimal busyDayAverage, BigDecimal calmDayAverage) {
    }

    public record ModelDto(double intercept, double perPoint, double r2, int weeks,
                           SpendingModel.Evaluation evaluation) {
    }

    public record HeavyWeekDto(HeavyWeek.Warning warning, LocalDate weekEnd, List<String> tips, UUID reserveGoalId,
                               BigDecimal reserved) {
    }

    public record Overview(DayDto today, List<DayDto> nextDays, List<WeekDto> weeks, List<CorrelationDto> correlations,
                           ModelDto model, HeavyWeekDto heavyWeek, int historyDays, int busyDayThreshold) {
    }

    public record ReserveRequest(LocalDate weekStart) {
    }

    public record ReserveResult(UUID goalId, String goalName, BigDecimal amount, BigDecimal reserved) {
    }

    // ------------------------------------------------------------------ analysis

    @Transactional(readOnly = true)
    public Overview overview(UUID userId) {
        Analysis a = analyse(userId);
        List<DayDto> next = a.future.stream().limit(14)
                .map(d -> new DayDto(d.date(), BusynessScore.score(d), BusynessScore.of(d), d)).toList();
        DayLoad todayLoad = a.future.getFirst();
        Optional<HeavyWeek.Warning> warning = a.warnings.stream().findFirst();
        HeavyWeekDto heavy = warning.map(w -> heavyDto(userId, w, a.correlations)).orElse(null);
        ModelDto model = a.model.map(m -> new ModelDto(round(m.intercept(), 0), round(m.slope(), 1),
                round(m.r2(), 3), m.weeks(), SpendingModel.evaluate(a.pastWeeks.stream()
                        .map(w -> new SpendingModel.Week(w.busyness(), w.spending())).toList()).orElse(null)))
                .orElse(null);
        List<WeekDto> weeks = new ArrayList<>();
        a.pastWeeks.forEach(w -> weeks.add(new WeekDto(w.start(), round(w.busyness(), 1), money(w.spending()),
                a.model.map(m -> money(m.predict(w.busyness()))).orElse(null), false, false)));
        a.futureWeeks.forEach((start, b) -> weeks.add(new WeekDto(start, round(b, 1), null,
                a.model.map(m -> money(m.predict(b))).orElse(null), true,
                a.warnings.stream().anyMatch(w -> w.weekStart().equals(start)))));
        return new Overview(new DayDto(todayLoad.date(), BusynessScore.score(todayLoad), BusynessScore.of(todayLoad),
                todayLoad), next, weeks, a.correlations, model, heavy, HISTORY_DAYS, BUSY_DAY);
    }

    /** Heavy weeks coming up, for the insight engine. */
    @Transactional(readOnly = true)
    public List<HeavyWeekDto> heavyWeeks(UUID userId) {
        Analysis a = analyse(userId);
        return a.warnings.stream().map(w -> heavyDto(userId, w, a.correlations)).toList();
    }

    record Analysis(List<HeavyWeek.PastWeek> pastWeeks, Map<LocalDate, Double> futureWeeks, List<DayLoad> future,
                    List<CorrelationDto> correlations, Optional<SpendingModel> model,
                    List<HeavyWeek.Warning> warnings) {
    }

    Analysis analyse(UUID userId) {
        LocalDate today = clock.today();
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate from = today.minusDays(HISTORY_DAYS);
        LocalDate lastFuture = thisMonday.plusWeeks(WEEKS_AHEAD + 1L).minusDays(1);
        List<DayLoad> loads = busyness.loads(userId, from, lastFuture);
        Map<LocalDate, Integer> score = new HashMap<>();
        loads.forEach(d -> score.put(d.date(), BusynessScore.score(d)));
        List<DayLoad> past = loads.stream().filter(d -> d.date().isBefore(today)).toList();
        List<DayLoad> future = loads.stream().filter(d -> !d.date().isBefore(today)).toList();

        List<Expense> expenses = spending.last(userId, HISTORY_DAYS);
        Map<LocalDate, Double> total = new HashMap<>();
        expenses.forEach(e -> total.merge(e.date(), e.amount().doubleValue(), Double::sum));

        // complete weeks only, from the first day with an expense
        LocalDate firstSpend = expenses.stream().map(Expense::date).min(Comparator.naturalOrder()).orElse(today);
        LocalDate firstMonday = firstSpend.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        List<HeavyWeek.PastWeek> weeks = new ArrayList<>();
        for (LocalDate w = firstMonday; w.plusDays(6).isBefore(today); w = w.plusWeeks(1)) {
            double b = 0;
            double s = 0;
            for (int i = 0; i < 7; i++) {
                b += score.getOrDefault(w.plusDays(i), 0);
                s += total.getOrDefault(w.plusDays(i), 0d);
            }
            weeks.add(new HeavyWeek.PastWeek(w, b / 7, s));
        }
        Optional<SpendingModel> model = SpendingModel.fit(weeks.stream()
                .map(w -> new SpendingModel.Week(w.busyness(), w.spending())).toList());

        Map<LocalDate, Double> futureWeeks = new LinkedHashMap<>();
        for (int k = 1; k <= WEEKS_AHEAD; k++) {
            LocalDate w = thisMonday.plusWeeks(k);
            double b = 0;
            for (int i = 0; i < 7; i++) {
                b += score.getOrDefault(w.plusDays(i), 0);
            }
            futureWeeks.put(w, b / 7);
        }
        List<HeavyWeek.Warning> warnings = new ArrayList<>();
        futureWeeks.forEach((w, b) -> HeavyWeek.check(w, b, weeks, model, minExtra).ifPresent(warnings::add));

        List<DayLoad> analysed = past.stream().filter(d -> !d.date().isBefore(firstSpend)).toList();
        return new Analysis(weeks, futureWeeks, future, correlations(analysed, score, expenses), model, warnings);
    }

    /** Pearson per category over the days with expense history (E25-02). */
    static List<CorrelationDto> correlations(List<DayLoad> days, Map<LocalDate, Integer> score,
                                             List<Expense> expenses) {
        if (days.isEmpty()) {
            return List.of();
        }
        Map<UUID, Map<LocalDate, Double>> byCategory = new HashMap<>();
        Map<UUID, String[]> names = new HashMap<>();
        for (Expense e : expenses) {
            byCategory.computeIfAbsent(e.categoryId(), k -> new HashMap<>())
                    .merge(e.date(), e.amount().doubleValue(), Double::sum);
            names.putIfAbsent(e.categoryId(), new String[]{e.category(),
                    e.topId().equals(e.categoryId()) ? null : e.topCategory()});
        }
        double[] x = days.stream().mapToDouble(d -> score.getOrDefault(d.date(), 0)).toArray();
        List<CorrelationDto> out = new ArrayList<>();
        byCategory.forEach((cat, perDay) -> {
            double[] y = days.stream().mapToDouble(d -> perDay.getOrDefault(d.date(), 0d)).toArray();
            Correlation.Result r = Correlation.pearson(x, y);
            if (r.spendingDays() < 3) {
                return;
            }
            double busySum = 0;
            double calmSum = 0;
            int busyDays = 0;
            int calmDays = 0;
            for (int i = 0; i < x.length; i++) {
                if (x[i] >= BUSY_DAY) {
                    busySum += y[i];
                    busyDays++;
                } else {
                    calmSum += y[i];
                    calmDays++;
                }
            }
            out.add(new CorrelationDto(cat, names.get(cat)[0], names.get(cat)[1], r,
                    busyDays == 0 ? null : money(busySum / busyDays), calmDays == 0 ? null : money(calmSum / calmDays)));
        });
        out.sort(Comparator.comparing((CorrelationDto c) -> !c.result().usable())
                .thenComparing(c -> -c.result().r()));
        return out;
    }

    private HeavyWeekDto heavyDto(UUID userId, HeavyWeek.Warning w, List<CorrelationDto> correlations) {
        List<String> tips = new ArrayList<>();
        List<CorrelationDto> rising = correlations.stream()
                .filter(c -> c.result().usable() && c.result().r() > 0).toList();
        for (CorrelationDto c : rising) {
            String name = (c.category() + " " + (c.parent() == null ? "" : c.parent())).toLowerCase(Locale.ROOT);
            if ((name.contains("food") || name.contains("dinner") || name.contains("lunch") || name.contains("snack")
                    || name.contains("deliver")) && tips.stream().noneMatch(t -> t.startsWith("Prepare"))) {
                tips.add("Prepare meals before the week starts: " + c.category() + " goes up on your busy days ("
                        + Money.rs(c.busyDayAverage()) + " instead of " + Money.rs(c.calmDayAverage()) + " a day).");
            } else if ((name.contains("transport") || name.contains("ride") || name.contains("taxi"))
                    && tips.stream().noneMatch(t -> t.startsWith("Plan"))) {
                tips.add("Plan cheaper transport: " + c.category() + " rises when you are busy, e.g. late rides home.");
            }
        }
        tips.add("Put " + Money.rs(money(w.reserve())) + " aside now so the busy week does not eat into "
                + "your other plans.");
        Optional<GoalDto> goal = savings.list(userId).stream().filter(g -> g.name().equals(goalName(w.weekStart())))
                .findFirst();
        return new HeavyWeekDto(w, w.weekStart().plusDays(6), tips, goal.map(GoalDto::id).orElse(null),
                goal.map(GoalDto::saved).orElse(null));
    }

    // ------------------------------------------------------------------ one-tap reserve (E25-04)

    static String goalName(LocalDate weekStart) {
        return "Busy week buffer · " + SHORT.format(weekStart);
    }

    /**
     * Puts the suggested amount aside in a savings goal for that week, so safe-to-spend leaves it alone. Running it
     * again only tops it up to the suggestion.
     */
    @Transactional
    public ReserveResult reserve(UUID userId, LocalDate weekStart) {
        HeavyWeek.Warning w = heavyWeeks(userId).stream().map(HeavyWeekDto::warning)
                .filter(x -> x.weekStart().equals(weekStart)).findFirst()
                .orElseThrow(() -> new BadRequestException("NOT_HEAVY", "That week is not expected to be heavy."));
        BigDecimal amount = money(w.reserve());
        String name = goalName(weekStart);
        GoalDto goal = savings.list(userId).stream().filter(g -> g.name().equals(name)).findFirst()
                .orElseGet(() -> savings.create(userId, new GoalRequest(name, amount, weekStart.plusDays(6))));
        BigDecimal missing = amount.subtract(goal.saved());
        if (missing.signum() > 0) {
            goal = savings.contribute(userId, goal.id(), new ContributionRequest(ContributionRequest.Kind.CONTRIBUTE,
                    missing, "Reserved for a busy week", null));
        }
        return new ReserveResult(goal.id(), name, amount, goal.saved());
    }

    private static BigDecimal money(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static double round(double v, int digits) {
        double f = Math.pow(10, digits);
        return Math.round(v * f) / f;
    }
}
