package com.dayora.balance.service;

import com.dayora.balance.domain.BalanceWeights;
import com.dayora.balance.math.BalanceScore;
import com.dayora.balance.math.BalanceScore.DimensionScore;
import com.dayora.balance.math.BalanceScore.Suggestion;
import com.dayora.balance.math.Dimension;
import com.dayora.balance.math.WeekInputs;
import com.dayora.balance.repository.BalanceWeightsRepository;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.time.AppClock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Life Balance Score of a user (E26): this week so far, the weekly history, weights and the weakest area. */
@Service
public class LifeBalanceService {

    static final int HISTORY_WEEKS = 12;

    private final BalanceInputs inputs;
    private final WeekStore store;
    private final BalanceWeightsRepository weightsRepo;
    private final ObjectMapper json;
    private final AppClock clock;

    public LifeBalanceService(BalanceInputs inputs, WeekStore store, BalanceWeightsRepository weightsRepo,
                              ObjectMapper json, AppClock clock) {
        this.inputs = inputs;
        this.store = store;
        this.weightsRepo = weightsRepo;
        this.json = json;
        this.clock = clock;
    }

    public record WeightsDto(@NotNull @Min(0) @Max(100) Integer financial, @NotNull @Min(0) @Max(100) Integer productivity,
                             @NotNull @Min(0) @Max(100) Integer learning, @NotNull @Min(0) @Max(100) Integer wellbeing) {
    }

    /** A week's result: score with the current weights, dimensions with their parts, and what went in. */
    public record WeekResult(LocalDate weekStart, LocalDate until, boolean complete, Integer score,
                             List<DimensionScore> dimensions, WeekInputs inputs) {
    }

    public record HistoryPoint(LocalDate weekStart, Integer score, Integer financial, Integer productivity,
                               Integer learning, Integer wellbeing) {
    }

    /**
     * @param current  this week up to yesterday; null on a Monday
     * @param change   current (or last week when there is no current) minus the week before
     */
    public record Overview(WeekResult current, WeekResult lastWeek, Integer change, List<HistoryPoint> history,
                           WeightsDto weights, Suggestion weakest) {
    }

    // ------------------------------------------------------------------ weights (E26-02)

    @Transactional(readOnly = true)
    public Map<Dimension, Integer> weights(UUID userId) {
        return weightsRepo.findById(userId).map(BalanceWeights::asMap).orElseGet(BalanceWeights::defaults);
    }

    @Transactional
    public WeightsDto saveWeights(UUID userId, WeightsDto req) {
        if (req.financial() + req.productivity() + req.learning() + req.wellbeing() != 100) {
            throw new BadRequestException("WEIGHTS_NOT_100", "The four weights must add up to 100%.");
        }
        BalanceWeights w = weightsRepo.findById(userId).orElseGet(() -> {
            BalanceWeights n = new BalanceWeights();
            n.setUserId(userId);
            return n;
        });
        w.setFinancial(req.financial());
        w.setProductivity(req.productivity());
        w.setLearning(req.learning());
        w.setWellbeing(req.wellbeing());
        weightsRepo.save(w);
        return dto(w.asMap());
    }

    private static WeightsDto dto(Map<Dimension, Integer> w) {
        return new WeightsDto(w.get(Dimension.FINANCIAL), w.get(Dimension.PRODUCTIVITY), w.get(Dimension.LEARNING),
                w.get(Dimension.WELLBEING));
    }

    // ------------------------------------------------------------------ weeks

    LocalDate thisMonday() {
        return clock.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** Calculates a week from the data (E26-01). */
    @Transactional(readOnly = true)
    public WeekResult calculate(UUID userId, LocalDate weekStart, Map<Dimension, Integer> weights) {
        WeekInputs in = inputs.week(userId, weekStart);
        Map<Dimension, DimensionScore> dims = BalanceScore.dimensions(in);
        Integer score = BalanceScore.weighted(scores(dims), weights);
        LocalDate until = weekStart.plusDays(Math.max(0, in.days() - 1L));
        return new WeekResult(weekStart, until, in.days() == 7, score, List.copyOf(dims.values()), in);
    }

    private static Map<Dimension, Integer> scores(Map<Dimension, DimensionScore> dims) {
        Map<Dimension, Integer> m = new EnumMap<>(Dimension.class);
        dims.forEach((k, v) -> m.put(k, v.score()));
        return m;
    }

    /** Calculates and stores a complete week; used by the weekly job and to fill gaps in the history (E26-03). */
    @Transactional
    public WeekResult storeWeek(UUID userId, LocalDate weekStart) {
        Map<Dimension, Integer> w = weights(userId);
        WeekResult r = calculate(userId, weekStart, w);
        Map<Dimension, Integer> dims = new EnumMap<>(Dimension.class);
        r.dimensions().forEach(d -> dims.put(d.dimension(), d.score()));
        store.save(userId, weekStart, dims, r.score(), details(r.inputs()), clock.now());
        return r;
    }

    private String details(WeekInputs in) {
        try {
            return json.writeValueAsString(in);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    @Transactional
    public Overview overview(UUID userId) {
        return build(userId, true);
    }

    /** For the Today card: the same numbers without the history, and without writing anything. */
    @Transactional(readOnly = true)
    public Overview glance(UUID userId) {
        return build(userId, false);
    }

    private Overview build(UUID userId, boolean withHistory) {
        Map<Dimension, Integer> w = weights(userId);
        LocalDate monday = thisMonday();
        LocalDate start = inputs.firstWeek(userId);
        List<HistoryPoint> history = new ArrayList<>();
        if (withHistory) {
            history = history(userId, monday, start, w);
        }
        WeekResult current = clock.today().equals(monday) ? null : calculate(userId, monday, w);
        WeekResult last = monday.minusWeeks(1).isBefore(start) ? null : calculate(userId, monday.minusWeeks(1), w);
        Integer before = null;
        if (current == null && last != null && !monday.minusWeeks(2).isBefore(start)) {
            before = withHistory
                    ? history.stream().filter(h -> h.weekStart().equals(monday.minusWeeks(2))).findFirst()
                    .map(HistoryPoint::score).orElse(null)
                    : calculate(userId, monday.minusWeeks(2), w).score();
        }
        Integer lastScore = last == null ? null : last.score();
        Integer change = current != null && current.score() != null
                ? (lastScore == null ? null : current.score() - lastScore)
                : (lastScore != null && before != null ? lastScore - before : null);
        WeekResult basis = current != null && current.score() != null ? current : last;
        Suggestion weakest = basis == null ? null : BalanceScore.weakest(basis.dimensions().stream()
                .collect(Collectors.toMap(DimensionScore::dimension, x -> x, (a, b) -> a,
                        () -> new EnumMap<>(Dimension.class))), basis.inputs(), w);
        return new Overview(current, last, change, history, dto(w), weakest);
    }

    /** Stored weeks, filling in the ones that are missing (first visit, or a missed weekly job). */
    private List<HistoryPoint> history(UUID userId, LocalDate monday, LocalDate start, Map<Dimension, Integer> w) {
        LocalDate first = monday.minusWeeks(HISTORY_WEEKS).isBefore(start) ? start : monday.minusWeeks(HISTORY_WEEKS);
        List<WeekStore.StoredWeek> stored = store.since(userId, first);
        Set<LocalDate> have = stored.stream().map(WeekStore.StoredWeek::weekStart).collect(Collectors.toSet());
        boolean filled = false;
        for (LocalDate d = first; d.isBefore(monday); d = d.plusWeeks(1)) {
            if (!have.contains(d)) {
                storeWeek(userId, d);
                filled = true;
            }
        }
        if (filled) {
            stored = store.since(userId, first);
        }
        List<HistoryPoint> history = new ArrayList<>();
        for (WeekStore.StoredWeek s : stored) {
            Map<Dimension, Integer> d = s.dimensions();
            history.add(new HistoryPoint(s.weekStart(), BalanceScore.weighted(d, w), d.get(Dimension.FINANCIAL),
                    d.get(Dimension.PRODUCTIVITY), d.get(Dimension.LEARNING), d.get(Dimension.WELLBEING)));
        }
        return history;
    }
}
