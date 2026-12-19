package com.dayora.notification.reminder;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.service.CalendarService;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import com.dayora.notification.reminder.ReminderPlanner.Armed;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reminders on anything in the calendar: tasks, events, deadlines, lectures, shifts and bills (E19-01). The item is
 * looked up again before firing, so finished or deleted items stay silent and moved items are announced on time.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    /** How far ahead the next occurrence is searched. */
    static final int HORIZON_DAYS = 90;
    /** All-day items (bills, untimed to-dos) count from this time, not from midnight. */
    static final LocalTime ALL_DAY_AT = LocalTime.of(9, 0);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final ReminderRepository reminders;
    private final CalendarService calendar;
    private final NotificationService notifications;
    private final AppClock clock;
    private final TransactionTemplate tx;

    public ReminderService(ReminderRepository reminders, CalendarService calendar, NotificationService notifications,
                           AppClock clock, PlatformTransactionManager txManager) {
        this.reminders = reminders;
        this.calendar = calendar;
        this.notifications = notifications;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    /** {@code offsets}: minutes before the item, e.g. 1440 and 60. An empty list removes all reminders. */
    public record ReminderRequest(@NotBlank @Size(max = 80) String itemId,
                                  @NotNull @Size(max = 5) Set<@NotNull @Min(0) @Max(43200) Integer> offsets) {
    }

    public record ReminderDto(UUID id, String itemId, String title, int offsetMinutes, Instant eventAt, Instant fireAt,
                              Instant snoozedUntil) {
    }

    public List<ReminderDto> list(UUID userId, String itemId) {
        var list = itemId == null ? reminders.findByUserIdOrderByFireAtAsc(userId)
                : reminders.findByUserIdAndItemIdOrderByOffsetMinutesDesc(userId, seriesId(itemId));
        return list.stream().map(ReminderService::dto).toList();
    }

    /** Replaces the reminders of one item. */
    public List<ReminderDto> save(UUID userId, ReminderRequest req) {
        String itemId = seriesId(req.itemId());
        List<CalendarItem> found = occurrences(userId, itemId);
        if (found.isEmpty() && !req.offsets().isEmpty()) {
            throw new NotFoundException("Calendar item");
        }
        List<Instant> starts = starts(found);
        Instant now = clock.now();
        tx.executeWithoutResult(t -> {
            List<Reminder> old = reminders.findByUserIdAndItemIdOrderByOffsetMinutesDesc(userId, itemId);
            old.stream().filter(r -> !req.offsets().contains(r.getOffsetMinutes())).forEach(reminders::delete);
            Set<Integer> add = new TreeSet<>(req.offsets());
            old.forEach(r -> add.remove(r.getOffsetMinutes()));
            for (int offset : add) {
                Armed armed = ReminderPlanner.next(starts, offset, now, null, false)
                        .orElseThrow(() -> new BadRequestException("REMINDER_IN_PAST",
                                "That reminder time has already passed. Choose a shorter one."));
                Reminder r = new Reminder();
                r.setUserId(userId);
                r.setItemId(itemId);
                r.setTitle(cut(found.get(0).title()));
                r.setOffsetMinutes(offset);
                r.setEventAt(armed.eventAt());
                r.setFireAt(armed.fireAt());
                reminders.save(r);
            }
        });
        return list(userId, itemId);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        reminders.delete(reminders.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Reminder")));
    }

    @Transactional
    public ReminderDto snooze(UUID userId, UUID id, int minutes) {
        Reminder r = reminders.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Reminder"));
        r.setSnoozedUntil(clock.now().plus(Duration.ofMinutes(minutes)));
        return dto(r);
    }

    // ---------------------------------------------------------------- jobs

    /** Every minute: announce what is due, then wait for the next occurrence. */
    public int fireDue() {
        int[] fired = {0};
        forEach(reminders.dueIds(clock.now()), r -> {
            Instant now = clock.now();
            List<CalendarItem> items = occurrences(r.getUserId(), r.getItemId());
            List<Instant> starts = starts(items);
            boolean snoozeOver = r.getSnoozedUntil() != null && !r.getSnoozedUntil().isAfter(now);
            boolean timeUp = r.getFireAt() != null && !r.getFireAt().isAfter(now);
            boolean due = timeUp && starts.contains(r.getEventAt());
            if (!items.isEmpty() && (due || snoozeOver)) {
                announce(r, items.get(0).title(), now);
                fired[0]++;
            }
            if (snoozeOver) {
                r.setSnoozedUntil(null);
            }
            if (due) {
                r.setLastEventAt(r.getEventAt());
            }
            if (timeUp) {
                arm(r, starts, now, !due);
            }
        });
        return fired[0];
    }

    /** Every few minutes: follow items that were moved, finished or deleted in their own module. */
    public int resync() {
        Instant now = clock.now();
        int[] changed = {0};
        forEach(reminders.idsToResync(now, now.minus(Duration.ofDays(31))), r -> {
            Instant before = r.getFireAt();
            List<Instant> starts = starts(occurrences(r.getUserId(), r.getItemId()));
            boolean moved = !starts.contains(r.getEventAt());
            if (moved || before == null) {
                arm(r, starts, now, moved);
            }
            if (!Objects.equals(before, r.getFireAt())) {
                changed[0]++;
            }
        });
        return changed[0];
    }

    @Transactional
    public int cleanUp() {
        return reminders.deleteFinished(clock.now().minus(Duration.ofDays(31)));
    }

    /** One transaction per reminder: a failing one is tried again on the next run and never blocks the others. */
    private void forEach(List<UUID> ids, Consumer<Reminder> action) {
        for (UUID id : ids) {
            try {
                tx.executeWithoutResult(t -> reminders.findById(id).ifPresent(action));
            } catch (RuntimeException e) {
                log.warn("Reminder {} could not be processed: {}", id, e.toString());
            }
        }
    }

    private static void arm(Reminder r, List<Instant> starts, Instant now, boolean allowLate) {
        Optional<Armed> next = ReminderPlanner.next(starts, r.getOffsetMinutes(), now, r.getLastEventAt(), allowLate);
        next.ifPresent(a -> r.setEventAt(a.eventAt()));
        r.setFireAt(next.map(Armed::fireAt).orElse(null));
    }

    private void announce(Reminder r, String title, Instant now) {
        notifications.notify(r.getUserId(), "REMINDER", Notification.Severity.INFO, title,
                "Starts or is due " + ReminderPlanner.lead(now, r.getEventAt()) + " ("
                        + WHEN.withZone(clock.zone()).format(r.getEventAt()) + ").",
                "/calendar?date=" + clock.toLocalDate(r.getEventAt()), "REMINDER", r.getId());
    }

    private List<CalendarItem> occurrences(UUID userId, String itemId) {
        LocalDate today = clock.today();
        return calendar.occurrences(userId, itemId, today.minusDays(1), today.plusDays(HORIZON_DAYS));
    }

    private List<Instant> starts(List<CalendarItem> items) {
        return items.stream().map(i -> i.allDay()
                ? clock.toLocalDate(i.start()).atTime(ALL_DAY_AT).atZone(clock.zone()).toInstant() : i.start())
                .sorted().toList();
    }

    static String seriesId(String itemId) {
        int at = itemId.indexOf('@');
        return at < 0 ? itemId : itemId.substring(0, at);
    }

    private static String cut(String s) {
        return s.length() <= 150 ? s : s.substring(0, 150);
    }

    private static ReminderDto dto(Reminder r) {
        return new ReminderDto(r.getId(), r.getItemId(), r.getTitle(), r.getOffsetMinutes(), r.getEventAt(),
                r.getFireAt(), r.getSnoozedUntil());
    }
}
