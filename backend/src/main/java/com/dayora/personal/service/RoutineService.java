package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.personal.domain.Routine;
import com.dayora.personal.domain.RoutineInstance;
import com.dayora.personal.domain.RoutineStep;
import com.dayora.personal.domain.RoutineStepCheck;
import com.dayora.personal.repository.RoutineInstanceRepository;
import com.dayora.personal.repository.RoutineRepository;
import com.dayora.personal.repository.RoutineStepCheckRepository;
import com.dayora.personal.repository.RoutineStepRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** E17-03: routines with ordered steps, a daily instance per scheduled day and step check-offs. */
@Service
public class RoutineService {

    static final int MAX_STEPS = 20;
    static final int RATE_DAYS = 30;

    private final RoutineRepository routines;
    private final RoutineStepRepository steps;
    private final RoutineInstanceRepository instances;
    private final RoutineStepCheckRepository checks;
    private final AppClock clock;

    public RoutineService(RoutineRepository routines, RoutineStepRepository steps, RoutineInstanceRepository instances,
                          RoutineStepCheckRepository checks, AppClock clock) {
        this.routines = routines;
        this.steps = steps;
        this.instances = instances;
        this.checks = checks;
        this.clock = clock;
    }

    public record RoutineRequest(@NotBlank @Size(max = 100) String name, @NotNull Routine.TimeOfDay timeOfDay,
                                 @NotEmpty List<Integer> days,
                                 @NotEmpty @Size(max = MAX_STEPS) List<@NotBlank @Size(max = 120) String> steps,
                                 @Min(1) @Max(600) Integer durationMinutes, Boolean active) {
    }

    public record StepDto(UUID id, String title) {
    }

    public record RoutineDto(UUID id, String name, Routine.TimeOfDay timeOfDay, List<Integer> days, int durationMinutes,
                             List<StepDto> steps, boolean active, int completionRate) {
    }

    public record InstanceStepDto(UUID id, String title, boolean done) {
    }

    public record InstanceDto(UUID id, UUID routineId, String name, Routine.TimeOfDay timeOfDay, LocalDate date,
                              boolean done, int progress, List<InstanceStepDto> steps) {
    }

    public record CheckRequest(boolean done) {
    }

    @Transactional(readOnly = true)
    public List<RoutineDto> list(UUID userId) {
        List<Routine> list = routines.findByUserIdOrderByTimeOfDayAscNameAsc(userId);
        Map<UUID, List<RoutineStep>> byRoutine = stepsOf(list.stream().map(Routine::getId).toList());
        LocalDate today = clock.today();
        Map<UUID, Long> done = instances.findByUserIdAndDateBetween(userId, today.minusDays(RATE_DAYS - 1L), today).stream()
                .filter(i -> i.getCompletedAt() != null)
                .collect(Collectors.groupingBy(RoutineInstance::getRoutineId, Collectors.counting()));
        return list.stream().map(r -> dto(r, byRoutine.getOrDefault(r.getId(), List.of()), done.getOrDefault(r.getId(), 0L), today)).toList();
    }

    @Transactional
    public RoutineDto create(UUID userId, RoutineRequest req) {
        Routine r = new Routine();
        r.setUserId(userId);
        apply(r, req);
        routines.save(r);
        replaceSteps(r, req.steps());
        return dto(r, steps.findByRoutineIdOrderBySortOrderAsc(r.getId()), 0, clock.today());
    }

    @Transactional
    public RoutineDto update(UUID userId, UUID id, RoutineRequest req) {
        Routine r = require(userId, id);
        apply(r, req);
        replaceSteps(r, req.steps());
        return list(userId).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        routines.delete(require(userId, id));
    }

    /** Today's (or another day's) routine instances, created on first view if the daily job has not run yet. */
    @Transactional
    public List<InstanceDto> day(UUID userId, LocalDate date) {
        LocalDate d = date == null ? clock.today() : date;
        if (d.isAfter(clock.today())) {
            throw new BadRequestException("FUTURE_DAY", "Routines can only be checked for today or earlier.");
        }
        List<Routine> scheduled = routines.findByUserIdOrderByTimeOfDayAscNameAsc(userId).stream()
                .filter(r -> r.isActive() && PersonalMath.onDay(r.getDaysMask(), d)).toList();
        Map<UUID, RoutineInstance> existing = instances.findByUserIdAndDate(userId, d).stream()
                .collect(Collectors.toMap(RoutineInstance::getRoutineId, i -> i));
        if (!d.equals(clock.today())) {
            // Past days show only what actually happened.
            scheduled = scheduled.stream().filter(r -> existing.containsKey(r.getId())).toList();
        }
        List<RoutineInstance> list = new ArrayList<>();
        for (Routine r : scheduled) {
            list.add(existing.computeIfAbsent(r.getId(), k -> newInstance(r, d)));
        }
        return instanceDtos(list, scheduled);
    }

    @Transactional
    public InstanceDto check(UUID userId, UUID instanceId, UUID stepId, boolean done) {
        RoutineInstance i = instances.findByIdAndUserId(instanceId, userId).orElseThrow(() -> new NotFoundException("Routine day"));
        List<RoutineStep> routineSteps = steps.findByRoutineIdOrderBySortOrderAsc(i.getRoutineId());
        if (routineSteps.stream().noneMatch(s -> s.getId().equals(stepId))) {
            throw new NotFoundException("Step");
        }
        var existing = checks.findByInstanceIdAndStepId(instanceId, stepId);
        if (done && existing.isEmpty()) {
            RoutineStepCheck c = new RoutineStepCheck();
            c.setUserId(userId);
            c.setInstanceId(instanceId);
            c.setStepId(stepId);
            checks.saveAndFlush(c);
        } else if (!done) {
            existing.ifPresent(c -> {
                checks.delete(c);
                checks.flush();
            });
        }
        Set<UUID> checked = checks.findByInstanceIdIn(List.of(instanceId)).stream().map(RoutineStepCheck::getStepId).collect(Collectors.toSet());
        boolean all = routineSteps.stream().allMatch(s -> checked.contains(s.getId()));
        i.setCompletedAt(all ? (i.getCompletedAt() == null ? clock.now() : i.getCompletedAt()) : null);
        Routine r = routines.findById(i.getRoutineId()).orElseThrow();
        return instanceDtos(List.of(i), List.of(r)).get(0);
    }

    /** Daily job: create today's instance for every active routine scheduled today. */
    @Transactional
    public int generateToday() {
        LocalDate today = clock.today();
        int created = 0;
        for (Routine r : routines.findByActiveTrue()) {
            if (PersonalMath.onDay(r.getDaysMask(), today) && instances.findByRoutineIdAndDate(r.getId(), today).isEmpty()) {
                newInstance(r, today);
                created++;
            }
        }
        return created;
    }

    /** Planned routine minutes in the range (personal time for E16-05). */
    @Transactional(readOnly = true)
    public long plannedMinutes(UUID userId, LocalDate from, LocalDate to) {
        long total = 0;
        for (Routine r : routines.findByUserIdOrderByTimeOfDayAscNameAsc(userId)) {
            if (!r.isActive()) {
                continue;
            }
            LocalDate start = clock.toLocalDate(r.getCreatedAt());
            LocalDate s = start.isAfter(from) ? start : from;
            if (!s.isAfter(to)) {
                total += (long) PersonalMath.scheduledDays(r.getDaysMask(), s, to) * r.getDurationMinutes();
            }
        }
        return total;
    }

    private RoutineInstance newInstance(Routine r, LocalDate d) {
        RoutineInstance i = new RoutineInstance();
        i.setUserId(r.getUserId());
        i.setRoutineId(r.getId());
        i.setDate(d);
        return instances.save(i);
    }

    private void apply(Routine r, RoutineRequest req) {
        r.setName(req.name().trim());
        r.setTimeOfDay(req.timeOfDay());
        r.setDaysMask(PersonalMath.mask(req.days()));
        r.setDurationMinutes(req.durationMinutes() == null ? 15 : req.durationMinutes());
        r.setActive(req.active() == null || req.active());
    }

    /** Keeps step ids by position so today's check-offs survive renaming a step. */
    private void replaceSteps(Routine r, List<String> titles) {
        List<String> clean = titles.stream().map(String::trim).filter(t -> !t.isEmpty()).toList();
        if (clean.isEmpty()) {
            throw new BadRequestException("NO_STEPS", "Add at least one step.");
        }
        List<RoutineStep> old = r.getId() == null ? List.of() : steps.findByRoutineIdOrderBySortOrderAsc(r.getId());
        for (int i = 0; i < clean.size(); i++) {
            RoutineStep s = i < old.size() ? old.get(i) : new RoutineStep();
            s.setUserId(r.getUserId());
            s.setRoutineId(r.getId());
            s.setTitle(clean.get(i));
            s.setSortOrder(i);
            steps.save(s);
        }
        for (int i = clean.size(); i < old.size(); i++) {
            steps.delete(old.get(i));
        }
        steps.flush();
    }

    private Routine require(UUID userId, UUID id) {
        return routines.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Routine"));
    }

    private Map<UUID, List<RoutineStep>> stepsOf(List<UUID> routineIds) {
        if (routineIds.isEmpty()) {
            return Map.of();
        }
        return steps.findByRoutineIdInOrderBySortOrderAsc(routineIds).stream()
                .collect(Collectors.groupingBy(RoutineStep::getRoutineId));
    }

    private List<InstanceDto> instanceDtos(List<RoutineInstance> list, List<Routine> rs) {
        Map<UUID, Routine> byId = rs.stream().collect(Collectors.toMap(Routine::getId, r -> r));
        Map<UUID, List<RoutineStep>> st = stepsOf(new ArrayList<>(byId.keySet()));
        Map<UUID, Set<UUID>> checked = list.isEmpty() ? Map.of() : checks.findByInstanceIdIn(list.stream().map(RoutineInstance::getId).toList())
                .stream().collect(Collectors.groupingBy(RoutineStepCheck::getInstanceId,
                        Collectors.mapping(RoutineStepCheck::getStepId, Collectors.toSet())));
        return list.stream().map(i -> {
            Routine r = byId.get(i.getRoutineId());
            List<RoutineStep> s = st.getOrDefault(i.getRoutineId(), List.of());
            Set<UUID> c = checked.getOrDefault(i.getId(), Set.of());
            List<InstanceStepDto> stepDtos = s.stream().map(x -> new InstanceStepDto(x.getId(), x.getTitle(), c.contains(x.getId()))).toList();
            long done = stepDtos.stream().filter(InstanceStepDto::done).count();
            return new InstanceDto(i.getId(), r.getId(), r.getName(), r.getTimeOfDay(), i.getDate(),
                    !s.isEmpty() && done == s.size(), PersonalMath.percent(done, s.size()), stepDtos);
        }).sorted(Comparator.comparing(InstanceDto::timeOfDay).thenComparing(InstanceDto::name)).toList();
    }

    private RoutineDto dto(Routine r, List<RoutineStep> s, long doneDays, LocalDate today) {
        LocalDate created = r.getCreatedAt() == null ? today : clock.toLocalDate(r.getCreatedAt());
        LocalDate from = today.minusDays(RATE_DAYS - 1L);
        int scheduled = PersonalMath.scheduledDays(r.getDaysMask(), created.isAfter(from) ? created : from, today);
        return new RoutineDto(r.getId(), r.getName(), r.getTimeOfDay(), PersonalMath.days(r.getDaysMask()), r.getDurationMinutes(),
                s.stream().map(x -> new StepDto(x.getId(), x.getTitle())).toList(), r.isActive(),
                Math.min(100, PersonalMath.percent(doneDays, scheduled)));
    }
}
