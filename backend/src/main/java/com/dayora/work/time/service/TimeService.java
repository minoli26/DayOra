package com.dayora.work.time.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.ProjectRef;
import com.dayora.work.task.service.WorkTaskService.TaskRef;
import com.dayora.work.time.domain.TimeEntry;
import com.dayora.work.time.repository.TimeEntryRepository;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** E16-03 / E16-04: timer, manual entries and estimated vs actual reports. */
@Service
public class TimeService {

    static final Duration MAX_ENTRY = Duration.ofHours(16);
    static final Duration FUTURE_SLACK = Duration.ofMinutes(1);

    private final TimeEntryRepository entries;
    private final WorkTaskService workTasks;
    private final AppClock clock;

    public TimeService(TimeEntryRepository entries, WorkTaskService workTasks, AppClock clock) {
        this.entries = entries;
        this.workTasks = workTasks;
        this.clock = clock;
    }

    public record StartRequest(UUID taskId, UUID projectId, @Size(max = 200) String description) {
    }

    public record EntryRequest(UUID taskId, UUID projectId, @Size(max = 200) String description,
                               @NotNull Instant startedAt, @NotNull Instant endedAt) {
    }

    public record TaskSummary(UUID id, String title) {
    }

    public record EntryDto(UUID id, TaskSummary task, ProjectRef project, String description, Instant startedAt,
                           Instant endedAt, long minutes, boolean running, TimeEntry.Source source) {
    }

    public record EstimateRow(UUID id, String title, ProjectRef project, Integer estimateMinutes, long actualMinutes,
                              Integer variancePercent) {
    }

    public record TimeReport(LocalDate from, LocalDate to, long totalMinutes, List<EstimateRow> tasks,
                             List<EstimateRow> projects) {
    }

    // ---------------------------------------------------------------- timer

    @Transactional(readOnly = true)
    public EntryDto running(UUID userId) {
        return entries.findByUserIdAndEndedAtIsNull(userId).map(e -> toDtos(userId, List.of(e)).get(0)).orElse(null);
    }

    @Transactional
    public EntryDto start(UUID userId, StartRequest req) {
        if (entries.findByUserIdAndEndedAtIsNull(userId).isPresent()) {
            throw new ConflictException("TIMER_RUNNING", "A timer is already running. Stop it first.");
        }
        TimeEntry e = new TimeEntry();
        e.setUserId(userId);
        link(userId, e, req.taskId(), req.projectId(), req.description());
        e.setStartedAt(clock.now());
        e.setSource(TimeEntry.Source.TIMER);
        try {
            entries.saveAndFlush(e);
        } catch (DataIntegrityViolationException ex) {
            // Two tabs pressed Start at once: the partial unique index keeps one running timer.
            throw new ConflictException("TIMER_RUNNING", "A timer is already running. Stop it first.");
        }
        return toDtos(userId, List.of(e)).get(0);
    }

    @Transactional
    public EntryDto stop(UUID userId) {
        TimeEntry e = entries.findByUserIdAndEndedAtIsNull(userId)
                .orElseThrow(() -> new ConflictException("NO_TIMER", "No timer is running."));
        Instant now = clock.now();
        Instant end = now.isAfter(e.getStartedAt()) ? now : e.getStartedAt().plusSeconds(1);
        // A forgotten timer is capped so a weekend away does not count as work.
        if (Duration.between(e.getStartedAt(), end).compareTo(MAX_ENTRY) > 0) {
            end = e.getStartedAt().plus(MAX_ENTRY);
        }
        e.setEndedAt(end);
        return toDtos(userId, List.of(e)).get(0);
    }

    // ---------------------------------------------------------------- manual entries

    @Transactional(readOnly = true)
    public List<EntryDto> list(UUID userId, LocalDate from, LocalDate to) {
        ScheduleService.checkRange(from, to);
        return toDtos(userId, entries.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId,
                clock.startOfDay(from), clock.startOfDay(to.plusDays(1)).minusNanos(1)));
    }

    @Transactional
    public EntryDto create(UUID userId, EntryRequest req) {
        TimeEntry e = new TimeEntry();
        e.setUserId(userId);
        e.setSource(TimeEntry.Source.MANUAL);
        apply(userId, e, req);
        return toDtos(userId, List.of(entries.save(e))).get(0);
    }

    @Transactional
    public EntryDto update(UUID userId, UUID id, EntryRequest req) {
        TimeEntry e = require(userId, id);
        if (e.getEndedAt() == null) {
            throw new BadRequestException("TIMER_RUNNING", "Stop the timer before editing this entry.");
        }
        apply(userId, e, req);
        return toDtos(userId, List.of(e)).get(0);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        entries.delete(require(userId, id));
    }

    private void apply(UUID userId, TimeEntry e, EntryRequest req) {
        if (!req.endedAt().isAfter(req.startedAt())) {
            throw new BadRequestException("END_BEFORE_START", "The entry must end after it starts.");
        }
        if (req.endedAt().isAfter(clock.now().plus(FUTURE_SLACK))) {
            throw new BadRequestException("FUTURE_ENTRY", "You can only log time that has already happened.");
        }
        if (Duration.between(req.startedAt(), req.endedAt()).compareTo(MAX_ENTRY) > 0) {
            throw new BadRequestException("ENTRY_TOO_LONG", "One entry can be at most 16 hours.");
        }
        Instant now = clock.now();
        boolean overlaps = entries.findOverlapping(userId, req.startedAt(), req.endedAt()).stream()
                .anyMatch(o -> !o.getId().equals(e.getId())
                        && ShiftMath.overlapMinutes(req.startedAt(), req.endedAt(), o.getStartedAt(),
                        o.getEndedAt() == null ? now : o.getEndedAt()) > 0);
        if (overlaps) {
            throw new ConflictException("ENTRY_OVERLAP", "This time overlaps another entry.");
        }
        link(userId, e, req.taskId(), req.projectId(), req.description());
        e.setStartedAt(req.startedAt());
        e.setEndedAt(req.endedAt());
    }

    /** Sets task and project; a task's own project wins. Needs a task or a description. */
    private void link(UUID userId, TimeEntry e, UUID taskId, UUID projectId, String description) {
        String text = description == null || description.isBlank() ? null : description.trim();
        if (projectId != null && !projectMap(userId).containsKey(projectId)) {
            throw new NotFoundException("Project");
        }
        UUID project = projectId;
        if (taskId != null) {
            TaskRef t = workTasks.taskRefs(userId, List.of(taskId)).stream().findFirst()
                    .orElseThrow(() -> new NotFoundException("Task"));
            if (t.projectId() != null) {
                project = t.projectId();
            }
        } else if (text == null) {
            throw new BadRequestException("TASK_OR_DESCRIPTION", "Pick a task or say what you worked on.");
        }
        e.setTaskId(taskId);
        e.setProjectId(project);
        e.setDescription(text);
    }

    private TimeEntry require(UUID userId, UUID id) {
        return entries.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Time entry"));
    }

    // ---------------------------------------------------------------- report

    /** Estimated vs actual per task and per project for entries that started in the period (E16-04). */
    @Transactional(readOnly = true)
    public TimeReport report(UUID userId, LocalDate from, LocalDate to) {
        ScheduleService.checkRange(from, to);
        List<EntryDto> list = list(userId, from, to);
        Set<UUID> taskIds = list.stream().map(EntryDto::task).filter(Objects::nonNull).map(TaskSummary::id)
                .collect(Collectors.toCollection(HashSet::new));
        Map<UUID, TaskRef> refs = workTasks.taskRefs(userId, taskIds).stream()
                .collect(Collectors.toMap(TaskRef::id, Function.identity()));
        Map<UUID, ProjectRef> projects = projectMap(userId);

        Map<UUID, Long> byTask = new LinkedHashMap<>();
        long noTask = 0;
        Map<UUID, Long> byProject = new LinkedHashMap<>();
        for (EntryDto e : list) {
            if (e.task() != null) {
                byTask.merge(e.task().id(), e.minutes(), Long::sum);
            } else {
                noTask += e.minutes();
            }
            if (e.project() != null) {
                byProject.merge(e.project().id(), e.minutes(), Long::sum);
            }
        }
        List<EstimateRow> tasks = new ArrayList<>();
        byTask.forEach((id, actual) -> {
            TaskRef t = refs.get(id);
            ProjectRef p = t == null || t.projectId() == null ? null : projects.get(t.projectId());
            Integer estimate = t == null ? null : t.estimateMinutes();
            tasks.add(new EstimateRow(id, t == null ? "Deleted task" : t.title(), p, estimate, actual,
                    ShiftMath.variancePercent(estimate, actual)));
        });
        tasks.sort(Comparator.comparingLong(EstimateRow::actualMinutes).reversed());
        if (noTask > 0) {
            tasks.add(new EstimateRow(null, "Other work (no task)", null, null, noTask, null));
        }
        List<EstimateRow> projectRows = new ArrayList<>();
        byProject.forEach((id, actual) -> {
            ProjectRef p = projects.get(id);
            Integer estimate = null;
            for (TaskRef t : refs.values()) {
                if (id.equals(t.projectId()) && t.estimateMinutes() != null) {
                    estimate = (estimate == null ? 0 : estimate) + t.estimateMinutes();
                }
            }
            projectRows.add(new EstimateRow(id, p == null ? "Deleted project" : p.name(), p, estimate, actual,
                    ShiftMath.variancePercent(estimate, actual)));
        });
        projectRows.sort(Comparator.comparingLong(EstimateRow::actualMinutes).reversed());
        long total = list.stream().mapToLong(EntryDto::minutes).sum();
        return new TimeReport(from, to, total, tasks, projectRows);
    }

    // ---------------------------------------------------------------- mapping

    private Map<UUID, ProjectRef> projectMap(UUID userId) {
        return workTasks.projectRefs(userId).stream().collect(Collectors.toMap(ProjectRef::id, Function.identity()));
    }

    private List<EntryDto> toDtos(UUID userId, List<TimeEntry> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, ProjectRef> projects = projectMap(userId);
        Set<UUID> taskIds = list.stream().map(TimeEntry::getTaskId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, TaskRef> tasks = workTasks.taskRefs(userId, taskIds).stream()
                .collect(Collectors.toMap(TaskRef::id, Function.identity()));
        Instant now = clock.now();
        return list.stream().map(e -> {
            TaskRef t = e.getTaskId() == null ? null : tasks.get(e.getTaskId());
            Instant end = e.getEndedAt() == null ? now : e.getEndedAt();
            return new EntryDto(e.getId(), t == null ? null : new TaskSummary(t.id(), t.title()),
                    e.getProjectId() == null ? null : projects.get(e.getProjectId()), e.getDescription(),
                    e.getStartedAt(), e.getEndedAt(), Math.max(0, Duration.between(e.getStartedAt(), end).toMinutes()),
                    e.getEndedAt() == null, e.getSource());
        }).toList();
    }
}
