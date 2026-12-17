package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import com.dayora.personal.domain.PersonalTask;
import com.dayora.personal.repository.PersonalTaskRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** E17-01 / E17-02: personal to-dos, reminders and completed vs pending statistics. */
@Service
public class PersonalTaskService {

    /** Reminders for to-dos without a time are based on this time of day. */
    static final LocalTime DEFAULT_TIME = LocalTime.of(9, 0);

    private final PersonalTaskRepository tasks;
    private final NotificationService notifications;
    private final AppClock clock;

    public PersonalTaskService(PersonalTaskRepository tasks, NotificationService notifications, AppClock clock) {
        this.tasks = tasks;
        this.notifications = notifications;
        this.clock = clock;
    }

    public enum View { TODAY, WEEK, ALL, DONE }

    public record TaskRequest(@NotBlank @Size(max = 150) String title, @Size(max = 5000) String notes,
                              @NotNull PersonalTask.Category category, LocalDate dueDate, LocalTime dueTime,
                              @Min(0) @Max(10080) Integer reminderMinutes, @Min(1) @Max(1440) Integer estimateMinutes) {
    }

    public record TaskDto(UUID id, String title, String notes, PersonalTask.Category category, LocalDate dueDate,
                          LocalTime dueTime, Integer reminderMinutes, Integer estimateMinutes, boolean done,
                          Instant completedAt, boolean overdue) {
    }

    public record DayCount(LocalDate date, long completed, long added) {
    }

    public record StatsDto(long pending, long overdue, long doneToday, long doneThisWeek, int completionRate,
                           List<DayCount> days) {
    }

    @Transactional(readOnly = true)
    public List<TaskDto> list(UUID userId, View view) {
        LocalDate today = clock.today();
        LocalDate sunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        Comparator<PersonalTask> byDue = Comparator.comparing(PersonalTask::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(PersonalTask::getDueTime, Comparator.nullsLast(Comparator.naturalOrder()));
        List<PersonalTask> list = switch (view) {
            case DONE -> tasks.findTop100ByUserIdAndDoneTrueOrderByCompletedAtDesc(userId);
            case TODAY -> tasks.findByUserIdAndDoneFalse(userId).stream()
                    .filter(t -> t.getDueDate() != null && !t.getDueDate().isAfter(today)).sorted(byDue).toList();
            case WEEK -> tasks.findByUserIdAndDoneFalse(userId).stream()
                    .filter(t -> t.getDueDate() != null && !t.getDueDate().isAfter(sunday)).sorted(byDue).toList();
            case ALL -> tasks.findByUserIdAndDoneFalse(userId).stream().sorted(byDue).toList();
        };
        return list.stream().map(t -> dto(t, today)).toList();
    }

    @Transactional
    public TaskDto create(UUID userId, TaskRequest req) {
        PersonalTask t = new PersonalTask();
        t.setUserId(userId);
        apply(t, req);
        return dto(tasks.save(t), clock.today());
    }

    @Transactional
    public TaskDto update(UUID userId, UUID id, TaskRequest req) {
        PersonalTask t = require(userId, id);
        apply(t, req);
        return dto(t, clock.today());
    }

    @Transactional
    public TaskDto setDone(UUID userId, UUID id, boolean done) {
        PersonalTask t = require(userId, id);
        if (done != t.isDone()) {
            t.setDone(done);
            t.setCompletedAt(done ? clock.now() : null);
        }
        return dto(t, clock.today());
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        tasks.delete(require(userId, id));
    }

    /** Counts for the stat cards and completed vs added per day for the last {@code days} days (E17-02). */
    @Transactional(readOnly = true)
    public StatsDto stats(UUID userId, int days) {
        if (days < 7 || days > 90) {
            throw new BadRequestException("BAD_DAYS", "days must be between 7 and 90.");
        }
        LocalDate today = clock.today();
        LocalDate from = today.minusDays(days - 1L);
        Instant fromInstant = clock.startOfDay(from);
        List<PersonalTask> pending = tasks.findByUserIdAndDoneFalse(userId);
        long overdue = pending.stream().filter(t -> isOverdue(t, today)).count();
        List<PersonalTask> completed = tasks.findByUserIdAndCompletedAtGreaterThanEqual(userId, fromInstant).stream()
                .filter(PersonalTask::isDone).toList();
        List<PersonalTask> added = tasks.findByUserIdAndCreatedAtGreaterThanEqual(userId, fromInstant);
        Map<LocalDate, Long> doneByDay = completed.stream()
                .collect(Collectors.groupingBy(t -> clock.toLocalDate(t.getCompletedAt()), Collectors.counting()));
        Map<LocalDate, Long> addedByDay = added.stream()
                .collect(Collectors.groupingBy(t -> clock.toLocalDate(t.getCreatedAt()), Collectors.counting()));
        List<DayCount> series = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            series.add(new DayCount(d, doneByDay.getOrDefault(d, 0L), addedByDay.getOrDefault(d, 0L)));
        }
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        long doneToday = doneByDay.getOrDefault(today, 0L);
        long doneWeek = completed.stream().filter(t -> !clock.toLocalDate(t.getCompletedAt()).isBefore(monday)).count();
        long addedDone = added.stream().filter(PersonalTask::isDone).count();
        return new StatsDto(pending.size(), overdue, doneToday, doneWeek, PersonalMath.percent(addedDone, added.size()), series);
    }

    /** Minutes of to-dos due in the range that have an estimate (personal time for E16-05). */
    @Transactional(readOnly = true)
    public long estimatedMinutes(UUID userId, LocalDate from, LocalDate to) {
        List<PersonalTask> all = new ArrayList<>(tasks.findByUserIdAndDoneFalse(userId));
        all.addAll(tasks.findByUserIdAndCompletedAtGreaterThanEqual(userId, clock.startOfDay(from)));
        return all.stream().filter(t -> t.getEstimateMinutes() != null && t.getDueDate() != null
                        && !t.getDueDate().isBefore(from) && !t.getDueDate().isAfter(to))
                .distinct().mapToLong(PersonalTask::getEstimateMinutes).sum();
    }

    /** Sends one notification per to-do once its reminder time has come (E17-01). */
    @Transactional
    public int sendDueReminders() {
        Instant now = clock.now();
        LocalDate today = clock.today();
        int sent = 0;
        for (PersonalTask t : tasks.findReminderCandidates(today.minusDays(1), today.plusDays(8))) {
            Instant due = t.getDueDate().atTime(t.getDueTime() == null ? DEFAULT_TIME : t.getDueTime())
                    .atZone(clock.zone()).toInstant();
            Instant remindAt = due.minus(Duration.ofMinutes(t.getReminderMinutes()));
            if (remindAt.isAfter(now)) {
                continue;
            }
            String when = t.getDueTime() == null ? "today" : "at " + t.getDueTime();
            if (!t.getDueDate().equals(today)) {
                when = t.getDueDate().isBefore(today) ? "overdue since " + t.getDueDate() : "on " + t.getDueDate();
            }
            notifications.notify(t.getUserId(), "PERSONAL_TASK_REMINDER", Notification.Severity.INFO,
                    "To-do: " + t.getTitle(), "Due " + when + ".", "/todos");
            t.setRemindedAt(now);
            sent++;
        }
        return sent;
    }

    private void apply(PersonalTask t, TaskRequest req) {
        if (req.dueTime() != null && req.dueDate() == null) {
            throw new BadRequestException("TIME_WITHOUT_DATE", "Set a due date before a time.");
        }
        if (req.reminderMinutes() != null && req.dueDate() == null) {
            throw new BadRequestException("REMINDER_WITHOUT_DATE", "A reminder needs a due date.");
        }
        boolean timingChanged = !Objects.equals(req.dueDate(), t.getDueDate())
                || !Objects.equals(req.dueTime(), t.getDueTime())
                || !Objects.equals(req.reminderMinutes(), t.getReminderMinutes());
        t.setTitle(req.title().trim());
        t.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
        t.setCategory(req.category());
        t.setDueDate(req.dueDate());
        t.setDueTime(req.dueTime());
        t.setReminderMinutes(req.reminderMinutes());
        t.setEstimateMinutes(req.estimateMinutes());
        if (timingChanged) {
            t.setRemindedAt(null);
        }
    }

    private PersonalTask require(UUID userId, UUID id) {
        return tasks.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("To-do"));
    }

    private static boolean isOverdue(PersonalTask t, LocalDate today) {
        return !t.isDone() && t.getDueDate() != null && t.getDueDate().isBefore(today);
    }

    private static TaskDto dto(PersonalTask t, LocalDate today) {
        return new TaskDto(t.getId(), t.getTitle(), t.getNotes(), t.getCategory(), t.getDueDate(), t.getDueTime(),
                t.getReminderMinutes(), t.getEstimateMinutes(), t.isDone(), t.getCompletedAt(), isOverdue(t, today));
    }
}
