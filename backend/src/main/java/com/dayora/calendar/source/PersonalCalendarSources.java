package com.dayora.calendar.source;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.personal.domain.Routine;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.personal.service.PersonalTaskService.TaskDto;
import com.dayora.personal.service.PersonalTaskService.TaskRequest;
import com.dayora.personal.service.RoutineService;
import com.dayora.personal.service.RoutineService.RoutineDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Personal module on the calendar: to-dos with a due date and daily routines. */
final class PersonalCalendarSources {

    private PersonalCalendarSources() {
    }

    /** Routines only say "morning / afternoon / evening"; the calendar places them at these times. */
    static LocalTime routineStart(Routine.TimeOfDay timeOfDay) {
        return switch (timeOfDay) {
            case MORNING -> LocalTime.of(7, 0);
            case AFTERNOON -> LocalTime.of(13, 0);
            case EVENING -> LocalTime.of(19, 0);
        };
    }

    @Component
    static class Tasks implements CalendarSource {

        private final PersonalTaskService tasks;
        private final AppClock clock;

        Tasks(PersonalTaskService tasks, AppClock clock) {
            this.tasks = tasks;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.PERSONAL_TASK);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            ZoneId zone = clock.zone();
            List<CalendarItem> out = new ArrayList<>();
            for (TaskDto t : tasks.list(userId, PersonalTaskService.View.ALL)) {
                if (t.dueDate() == null || t.dueDate().isBefore(from) || t.dueDate().isAfter(to)) {
                    continue;
                }
                boolean timed = t.dueTime() != null;
                Instant start = timed ? t.dueDate().atTime(t.dueTime()).atZone(zone).toInstant()
                        : t.dueDate().atStartOfDay(zone).toInstant();
                Instant end = !timed ? t.dueDate().plusDays(1).atStartOfDay(zone).toInstant()
                        : t.estimateMinutes() == null ? start : start.plusSeconds(t.estimateMinutes() * 60L);
                out.add(new CalendarItem(CalendarItem.idOf(SourceType.PERSONAL_TASK, t.id(), null),
                        SourceType.PERSONAL_TASK, t.id(), t.title(), start, end, !timed,
                        SourceType.PERSONAL_TASK.category(), null, false, false, true,
                        timed && t.estimateMinutes() != null, null, null, null, t.category().name()));
            }
            return out;
        }

        @Override
        public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            TaskDto t = tasks.list(userId, PersonalTaskService.View.ALL).stream().filter(x -> x.id().equals(id))
                    .findFirst().orElseThrow(() -> new NotFoundException("Task"));
            ZonedDateTime start = newStart.atZone(clock.zone());
            // dropped on a day (month view / all-day row) keeps an untimed task untimed
            boolean allDay = start.toLocalTime().equals(LocalTime.MIDNIGHT) && t.dueTime() == null;
            tasks.update(userId, id, new TaskRequest(t.title(), t.notes(), t.category(), start.toLocalDate(),
                    allDay ? null : start.toLocalTime(), t.reminderMinutes(), t.estimateMinutes()));
        }
    }

    @Component
    static class Routines implements CalendarSource {

        private final RoutineService routines;
        private final AppClock clock;

        Routines(RoutineService routines, AppClock clock) {
            this.routines = routines;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.ROUTINE);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            ZoneId zone = clock.zone();
            List<CalendarItem> out = new ArrayList<>();
            for (RoutineDto r : routines.list(userId)) {
                if (!r.active()) {
                    continue;
                }
                for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                    if (!r.days().contains(d.getDayOfWeek().getValue())) {
                        continue;
                    }
                    Instant start = d.atTime(routineStart(r.timeOfDay())).atZone(zone).toInstant();
                    out.add(new CalendarItem(CalendarItem.idOf(SourceType.ROUTINE, r.id(), d), SourceType.ROUTINE,
                            r.id(), r.name(), start, start.plusSeconds(r.durationMinutes() * 60L), false,
                            SourceType.ROUTINE.category(), null, false, true, false, true, null, null, null,
                            r.steps().size() + " steps"));
                }
            }
            return out;
        }
    }
}
