package com.dayora.calendar.service;

import com.dayora.calendar.domain.CalendarEvent;
import com.dayora.calendar.domain.CalendarEventException;
import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.Category;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.repository.CalendarEventExceptionRepository;
import com.dayora.calendar.repository.CalendarEventRepository;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The user's own calendar events (E18-01/E18-04): one-off or repeating (RRULE), with "this event" exceptions.
 * It is also the {@link CalendarSource} for {@link SourceType#CUSTOM}.
 */
@Service
public class CustomEventService implements CalendarSource {

    /** Window around the requested range in which moved occurrences are looked for. */
    private static final int MOVED_SLACK_DAYS = 31;

    private final CalendarEventRepository events;
    private final CalendarEventExceptionRepository exceptions;
    private final ApplicationEventPublisher publisher;
    private final AppClock clock;

    public CustomEventService(CalendarEventRepository events, CalendarEventExceptionRepository exceptions,
                              ApplicationEventPublisher publisher, AppClock clock) {
        this.events = events;
        this.exceptions = exceptions;
        this.publisher = publisher;
        this.clock = clock;
    }

    public record EventRequest(@NotBlank @Size(max = 120) String title, @Size(max = 1000) String notes,
                               @Size(max = 200) String location, @NotNull Instant start, @NotNull Instant end,
                               Boolean allDay, Category category,
                               @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "use a colour like #6366f1") String color,
                               @Size(max = 200) String recurrence, Boolean fixed) {
    }

    public record EventDto(UUID id, String title, String notes, String location, Instant start, Instant end,
                           boolean allDay, Category category, String color, String recurrence, boolean fixed) {
    }

    // ------------------------------------------------------------------ CRUD

    @Transactional(readOnly = true)
    public EventDto get(UUID userId, UUID id) {
        return dto(require(userId, id));
    }

    @Transactional
    public EventDto create(UUID userId, EventRequest req) {
        CalendarEvent e = new CalendarEvent();
        e.setUserId(userId);
        apply(e, req);
        EventDto dto = dto(events.save(e));
        publisher.publishEvent(new CalendarChangedEvent(userId));
        return dto;
    }

    @Transactional
    public EventDto update(UUID userId, UUID id, EventRequest req) {
        CalendarEvent e = require(userId, id);
        boolean ruleChanged = !java.util.Objects.equals(e.getRecurrence(), normalisedRule(req.recurrence()))
                || !e.getStartAt().equals(req.start());
        apply(e, req);
        if (ruleChanged) {
            // occurrence dates no longer line up with the old exceptions
            exceptions.deleteByEventId(id);
        }
        publisher.publishEvent(new CalendarChangedEvent(userId));
        return dto(e);
    }

    /** Deletes the whole event, or (scope THIS) cancels one occurrence of a repeating event. */
    @Transactional
    public void delete(UUID userId, UUID id, LocalDate occurrence, MoveScope scope) {
        CalendarEvent e = require(userId, id);
        if (scope == MoveScope.THIS && e.getRecurrence() != null) {
            if (occurrence == null) {
                throw new BadRequestException("OCCURRENCE_REQUIRED", "Say which occurrence to remove.");
            }
            CalendarEventException x = exceptionFor(userId, e, occurrence);
            x.setCancelled(true);
            exceptions.save(x);
        } else {
            exceptions.deleteByEventId(id);
            events.delete(e);
        }
        publisher.publishEvent(new CalendarChangedEvent(userId));
    }

    // ------------------------------------------------------------------ CalendarSource

    @Override
    public Set<SourceType> types() {
        return Set.of(SourceType.CUSTOM);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
        ZoneId zone = clock.zone();
        Instant windowStart = clock.startOfDay(from);
        Instant windowEnd = clock.startOfDay(to.plusDays(1));
        List<CalendarEvent> list = events.findCandidates(userId,
                clock.startOfDay(from.minusDays(MOVED_SLACK_DAYS)), clock.startOfDay(to.plusDays(MOVED_SLACK_DAYS + 1)));
        Map<UUID, List<CalendarEventException>> byEvent = list.isEmpty() ? Map.of()
                : exceptions.findByUserIdAndEventIdIn(userId, list.stream().map(CalendarEvent::getId).toList())
                .stream().collect(Collectors.groupingBy(CalendarEventException::getEventId));
        List<CalendarItem> out = new ArrayList<>();
        for (CalendarEvent e : list) {
            if (e.getRecurrence() == null) {
                if (e.getStartAt().isBefore(windowEnd) && e.getEndAt().isAfter(windowStart)
                        || e.getStartAt().equals(windowStart)) {
                    out.add(item(e, null, e.getStartAt(), e.getEndAt()));
                }
                continue;
            }
            Map<LocalDate, CalendarEventException> ex = byEvent.getOrDefault(e.getId(), List.of()).stream()
                    .collect(Collectors.toMap(CalendarEventException::getOccurrenceDate, Function.identity()));
            RecurrenceRule rule = RecurrenceRule.parse(e.getRecurrence());
            var start = e.getStartAt().atZone(zone);
            Duration length = Duration.between(e.getStartAt(), e.getEndAt());
            for (LocalDate d : rule.occurrences(start.toLocalDate(), from.minusDays(MOVED_SLACK_DAYS),
                    to.plusDays(MOVED_SLACK_DAYS))) {
                CalendarEventException x = ex.get(d);
                if (x != null && x.isCancelled()) {
                    continue;
                }
                Instant s = x != null && x.getNewStart() != null ? x.getNewStart()
                        : d.atTime(start.toLocalTime()).atZone(zone).toInstant();
                Instant en = x != null && x.getNewEnd() != null ? x.getNewEnd() : s.plus(length);
                if (s.isBefore(windowEnd) && (en.isAfter(windowStart) || s.equals(windowStart))) {
                    out.add(item(e, d, s, en));
                }
            }
        }
        return out;
    }

    /**
     * THIS: only the dragged occurrence moves (stored as an exception). ALL: the series start shifts by the same
     * amount as the dragged occurrence, keeping the new length; weekly BYDAY days shift with it.
     */
    @Override
    @Transactional
    public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd, MoveScope scope) {
        CalendarEvent e = require(userId, id);
        if (e.getRecurrence() == null) {
            e.setStartAt(newStart);
            e.setEndAt(newEnd);
        } else if (scope == MoveScope.THIS) {
            CalendarEventException x = exceptionFor(userId, e, occurrence);
            x.setCancelled(false);
            x.setNewStart(newStart);
            x.setNewEnd(newEnd);
            exceptions.save(x);
        } else {
            ZoneId zone = clock.zone();
            Instant original = occurrence.atTime(e.getStartAt().atZone(zone).toLocalTime()).atZone(zone).toInstant();
            Duration shift = Duration.between(original, newStart);
            Instant seriesStart = e.getStartAt().atZone(zone).plus(shift).toInstant();
            long dayShift = ChronoUnit.DAYS.between(occurrence, newStart.atZone(zone).toLocalDate());
            RecurrenceRule rule = RecurrenceRule.parse(e.getRecurrence());
            if (!rule.byDay().isEmpty() && dayShift != 0) {
                Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
                rule.byDay().forEach(d -> days.add(d.plus(dayShift)));
                rule = new RecurrenceRule(rule.freq(), rule.interval(), days, rule.count(),
                        rule.until() == null ? null : rule.until().plusDays(dayShift));
            } else if (rule.until() != null && dayShift != 0) {
                rule = new RecurrenceRule(rule.freq(), rule.interval(), rule.byDay(), rule.count(),
                        rule.until().plusDays(dayShift));
            }
            e.setRecurrence(rule.format());
            e.setStartAt(seriesStart);
            e.setEndAt(seriesStart.plus(Duration.between(newStart, newEnd)));
            exceptions.deleteByEventId(id);
        }
        publisher.publishEvent(new CalendarChangedEvent(userId));
    }

    // ------------------------------------------------------------------ helpers

    private CalendarItem item(CalendarEvent e, LocalDate occurrence, Instant start, Instant end) {
        Category category = e.getCategory() == null ? Category.OTHER : e.getCategory();
        return new CalendarItem(CalendarItem.idOf(SourceType.CUSTOM, e.getId(), occurrence), SourceType.CUSTOM,
                e.getId(), e.getTitle(), start, end, e.isAllDay(), category,
                e.getColor() == null ? category.color() : e.getColor(), e.isFixed(), e.getRecurrence() != null,
                true, !e.isAllDay(), e.getLocation(), null, null, e.getNotes());
    }

    private CalendarEventException exceptionFor(UUID userId, CalendarEvent e, LocalDate occurrence) {
        RecurrenceRule rule = RecurrenceRule.parse(e.getRecurrence());
        if (!rule.occursOn(e.getStartAt().atZone(clock.zone()).toLocalDate(), occurrence)) {
            throw new BadRequestException("NO_SUCH_OCCURRENCE", "The event does not happen on " + occurrence + ".");
        }
        return exceptions.findByEventIdAndOccurrenceDate(e.getId(), occurrence).orElseGet(() -> {
            CalendarEventException x = new CalendarEventException();
            x.setUserId(userId);
            x.setEventId(e.getId());
            x.setOccurrenceDate(occurrence);
            return x;
        });
    }

    private void apply(CalendarEvent e, EventRequest req) {
        boolean allDay = Boolean.TRUE.equals(req.allDay());
        Instant start = req.start();
        Instant end = req.end();
        if (allDay) {
            ZoneId zone = clock.zone();
            LocalDate first = start.atZone(zone).toLocalDate();
            LocalDate last = end.atZone(zone).toLocalDate();
            start = clock.startOfDay(first);
            end = clock.startOfDay(last.isAfter(first) ? last : first.plusDays(1));
        }
        if (end.isBefore(start)) {
            throw new BadRequestException("END_BEFORE_START", "The event must end after it starts.");
        }
        if (Duration.between(start, end).toDays() > 31) {
            throw new BadRequestException("EVENT_TOO_LONG", "An event can last at most 31 days.");
        }
        e.setTitle(req.title().trim());
        e.setNotes(req.notes());
        e.setLocation(req.location());
        e.setStartAt(start);
        e.setEndAt(end);
        e.setAllDay(allDay);
        e.setCategory(req.category() == null ? Category.OTHER : req.category());
        e.setColor(req.color());
        e.setRecurrence(normalisedRule(req.recurrence()));
        e.setFixed(Boolean.TRUE.equals(req.fixed()));
    }

    private static String normalisedRule(String text) {
        return text == null || text.isBlank() ? null : RecurrenceRule.parse(text).format();
    }

    private CalendarEvent require(UUID userId, UUID id) {
        return events.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Calendar event"));
    }

    private static EventDto dto(CalendarEvent e) {
        return new EventDto(e.getId(), e.getTitle(), e.getNotes(), e.getLocation(), e.getStartAt(), e.getEndAt(),
                e.isAllDay(), e.getCategory(), e.getColor(), e.getRecurrence(), e.isFixed());
    }
}
