package com.dayora.calendar.source;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.work.task.domain.WorkTask;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.TaskDto;
import com.dayora.work.task.service.WorkTaskService.TaskFilter;
import com.dayora.work.task.service.WorkTaskService.TaskRequest;
import com.dayora.work.time.service.ScheduleService;
import com.dayora.work.time.service.ScheduleService.MeetingDto;
import com.dayora.work.time.service.ScheduleService.MeetingRequest;
import com.dayora.work.time.service.ScheduleService.ShiftDto;
import com.dayora.work.time.service.ScheduleService.ShiftRequest;
import com.dayora.work.time.service.ShiftMath;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Work module on the calendar: meetings, shifts and task due times. */
final class WorkCalendarSources {

    private WorkCalendarSources() {
    }

    @Component
    static class Meetings implements CalendarSource {

        private final ScheduleService schedule;

        Meetings(ScheduleService schedule) {
            this.schedule = schedule;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.MEETING);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            return schedule.listMeetings(userId, from, to).stream().map(m -> new CalendarItem(
                    CalendarItem.idOf(SourceType.MEETING, m.id(), null), SourceType.MEETING, m.id(), m.title(),
                    m.startsAt(), m.endsAt(), false, SourceType.MEETING.category(),
                    m.project() == null ? null : m.project().color(), false, false, true, true, m.location(),
                    m.link(), null, m.project() == null ? null : m.project().name())).toList();
        }

        @Override
        public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            MeetingDto m = schedule.listMeetings(userId, occurrence, occurrence).stream()
                    .filter(x -> x.id().equals(id)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Meeting"));
            schedule.updateMeeting(userId, id, new MeetingRequest(m.title(), newStart, newEnd, m.location(), m.link(),
                    m.notes(), m.reminderMinutes(), m.project() == null ? null : m.project().id()));
        }
    }

    @Component
    static class Shifts implements CalendarSource {

        private final ScheduleService schedule;
        private final AppClock clock;

        Shifts(ScheduleService schedule, AppClock clock) {
            this.schedule = schedule;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.SHIFT);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            ZoneId zone = clock.zone();
            List<CalendarItem> out = new ArrayList<>();
            for (ShiftDto s : schedule.listShifts(userId)) {
                int mask = ShiftMath.mask(s.days());
                // a night shift that started the day before the window still shows
                for (LocalDate d : ShiftMath.occurrences(mask, s.fromDate(), s.toDate(), from.minusDays(1), to)) {
                    Instant start = d.atTime(s.startTime()).atZone(zone).toInstant();
                    LocalDate endDay = s.endTime().isAfter(s.startTime()) ? d : d.plusDays(1);
                    Instant end = endDay.atTime(s.endTime()).atZone(zone).toInstant();
                    if (d.isBefore(from) && endDay.isBefore(from)) {
                        continue;
                    }
                    out.add(new CalendarItem(CalendarItem.idOf(SourceType.SHIFT, s.id(), d), SourceType.SHIFT, s.id(),
                            s.title(), start, end, false, SourceType.SHIFT.category(), s.color(), s.fixed(), true,
                            true, true, s.location(), null, null, null));
                }
            }
            return out;
        }

        /**
         * A shift is a weekly pattern, so a move changes the whole series: the weekday of the dragged occurrence is
         * swapped for the new weekday and the times are replaced.
         */
        @Override
        public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            if (scope != MoveScope.ALL) {
                throw new BadRequestException("SERIES_ONLY", "Shift times change for every week; choose 'all events'.");
            }
            ShiftDto s = schedule.listShifts(userId).stream().filter(x -> x.id().equals(id)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Shift"));
            ZonedDateTime start = newStart.atZone(clock.zone());
            ZonedDateTime end = newEnd.atZone(clock.zone());
            TreeSet<Integer> days = new TreeSet<>(s.days());
            days.remove(occurrence.getDayOfWeek().getValue());
            days.add(start.getDayOfWeek().getValue());
            schedule.updateShift(userId, id, new ShiftRequest(s.title(), new ArrayList<>(days), start.toLocalTime(),
                    end.toLocalTime(), s.fromDate(), s.toDate(), s.location(), s.fixed(), s.color()));
        }
    }

    @Component
    static class Tasks implements CalendarSource {

        private final WorkTaskService tasks;
        private final AppClock clock;

        Tasks(WorkTaskService tasks, AppClock clock) {
            this.tasks = tasks;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.WORK_TASK);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            Instant a = clock.startOfDay(from);
            Instant b = clock.startOfDay(to.plusDays(1));
            return open(userId).stream()
                    .filter(t -> t.dueAt() != null && !t.dueAt().isBefore(a) && t.dueAt().isBefore(b))
                    .map(t -> new CalendarItem(CalendarItem.idOf(SourceType.WORK_TASK, t.id(), null),
                            SourceType.WORK_TASK, t.id(), "Due: " + t.title(), t.dueAt(), t.dueAt(), false,
                            SourceType.WORK_TASK.category(), t.project() == null ? null : t.project().color(),
                            false, false, true, false, null, null, null, t.priority().name()))
                    .toList();
        }

        /** Dragging a task changes its due time. */
        @Override
        public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            TaskDto t = tasks.getTask(userId, id);
            tasks.updateTask(userId, id, new TaskRequest(t.title(), t.description(),
                    t.project() == null ? null : t.project().id(), t.priority(), t.status(), newStart,
                    t.estimateMinutes(), t.tags(), t.important(), t.urgent()));
        }

        private List<TaskDto> open(UUID userId) {
            return tasks.listTasks(userId, new TaskFilter(null, null, null, null, null, null, null)).stream()
                    .filter(t -> t.status() != WorkTask.Status.DONE).toList();
        }
    }
}
