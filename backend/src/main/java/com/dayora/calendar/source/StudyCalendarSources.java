package com.dayora.calendar.source;

import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ClassDto;
import com.dayora.study.academic.service.AcademicService.SlotRequest;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.service.StudyService;
import com.dayora.study.session.service.StudyService.SessionDto;
import com.dayora.study.session.service.StudyService.SessionRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Study module on the calendar: lectures, exams, assignment deadlines and planned study sessions. */
final class StudyCalendarSources {

    private StudyCalendarSources() {
    }

    @Component
    static class Lectures implements CalendarSource {

        private final AcademicService academic;
        private final AppClock clock;

        Lectures(AcademicService academic, AppClock clock) {
            this.academic = academic;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.LECTURE);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            ZoneId zone = clock.zone();
            return academic.classes(userId, from, to).stream().map(c -> new CalendarItem(
                    CalendarItem.idOf(SourceType.LECTURE, c.slotId(), c.date()), SourceType.LECTURE, c.slotId(),
                    c.moduleCode() + " " + c.moduleName() + (c.type() == null ? "" : " (" + c.type() + ")"),
                    c.date().atTime(c.startTime()).atZone(zone).toInstant(),
                    c.date().atTime(c.endTime()).atZone(zone).toInstant(),
                    false, SourceType.LECTURE.category(), c.color(), c.fixed(), true, true, true,
                    c.venue(), c.link(), c.moduleId(), null)).toList();
        }

        /** A lecture slot repeats weekly, so moving one always moves the whole series (scope ALL). */
        @Override
        public void move(UUID userId, UUID slotId, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            if (scope != MoveScope.ALL) {
                throw new BadRequestException("SERIES_ONLY", "Lecture times change for every week; choose 'all events'.");
            }
            ClassDto c = academic.classes(userId, occurrence, occurrence).stream().filter(x -> x.slotId().equals(slotId))
                    .findFirst().orElseThrow(() -> new NotFoundException("Lecture"));
            var start = newStart.atZone(clock.zone());
            var end = newEnd.atZone(clock.zone());
            if (!start.toLocalDate().equals(end.toLocalDate())) {
                throw new BadRequestException("SAME_DAY", "A lecture must start and end on the same day.");
            }
            academic.updateSlot(userId, slotId, new SlotRequest(start.getDayOfWeek().getValue(), start.toLocalTime(),
                    end.toLocalTime(), c.type(), c.venue(), c.link(), c.fixed()));
        }
    }

    @Component
    static class Exams implements CalendarSource {

        private final AssessmentService assessments;
        private final AppClock clock;

        Exams(AssessmentService assessments, AppClock clock) {
            this.assessments = assessments;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.EXAM);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            Instant a = clock.startOfDay(from);
            Instant b = clock.startOfDay(to.plusDays(1));
            return assessments.listExams(userId, null).stream()
                    .filter(e -> e.startsAt() != null && e.startsAt().isBefore(b)
                            && !e.startsAt().plus(Duration.ofMinutes(e.durationMinutes())).isBefore(a))
                    .map(e -> new CalendarItem(CalendarItem.idOf(SourceType.EXAM, e.id(), null), SourceType.EXAM,
                            e.id(), "Exam: " + e.title(), e.startsAt(),
                            e.startsAt().plus(Duration.ofMinutes(e.durationMinutes())), false,
                            SourceType.EXAM.category(), e.module() == null ? null : e.module().color(),
                            true, false, false, true, e.venue(), null,
                            e.module() == null ? null : e.module().id(),
                            e.module() == null ? null : e.module().code()))
                    .toList();
        }
    }

    @Component
    static class Assignments implements CalendarSource {

        private final AssessmentService assessments;
        private final AppClock clock;

        Assignments(AssessmentService assessments, AppClock clock) {
            this.assessments = assessments;
            this.clock = clock;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.ASSIGNMENT);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            Instant a = clock.startOfDay(from);
            Instant b = clock.startOfDay(to.plusDays(1));
            return assessments.listAssignments(userId, null, null).stream()
                    .filter(x -> x.status() == Assignment.Status.NOT_STARTED || x.status() == Assignment.Status.IN_PROGRESS)
                    .filter(x -> x.dueAt() != null && !x.dueAt().isBefore(a) && x.dueAt().isBefore(b))
                    .map(x -> new CalendarItem(CalendarItem.idOf(SourceType.ASSIGNMENT, x.id(), null),
                            SourceType.ASSIGNMENT, x.id(), "Due: " + x.title(), x.dueAt(), x.dueAt(), false,
                            SourceType.ASSIGNMENT.category(), x.module() == null ? null : x.module().color(),
                            false, false, false, false, null, null,
                            x.module() == null ? null : x.module().id(), x.progress() + "% done"))
                    .toList();
        }
    }

    @Component
    static class StudySessions implements CalendarSource {

        private final StudyService study;

        StudySessions(StudyService study) {
            this.study = study;
        }

        @Override
        public Set<SourceType> types() {
            return Set.of(SourceType.STUDY_SESSION);
        }

        @Override
        public List<CalendarItem> items(UUID userId, LocalDate from, LocalDate to) {
            return study.sessions(userId, from, to).stream()
                    .filter(s -> s.status() != StudySession.Status.SKIPPED)
                    .map(s -> new CalendarItem(CalendarItem.idOf(SourceType.STUDY_SESSION, s.id(), null),
                            SourceType.STUDY_SESSION, s.id(),
                            s.title() != null && !s.title().isBlank() ? s.title()
                                    : "Study" + (s.module() == null ? "" : ": " + s.module().code()),
                            s.plannedStart(), s.plannedEnd(), false, SourceType.STUDY_SESSION.category(),
                            s.module() == null ? null : s.module().color(), false, false,
                            s.status() == StudySession.Status.PLANNED, true, null, null,
                            s.module() == null ? null : s.module().id(), s.status().name()))
                    .toList();
        }

        @Override
        public void move(UUID userId, UUID id, LocalDate occurrence, Instant newStart, Instant newEnd,
                         MoveScope scope) {
            SessionDto s = study.sessions(userId, occurrence, occurrence).stream()
                    .filter(x -> x.id().equals(id)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Study session"));
            int minutes = (int) Duration.between(newStart, newEnd).toMinutes();
            study.update(userId, id, new SessionRequest(s.module().id(), s.assignmentId(), s.title(), newStart,
                    minutes, s.notes()));
        }
    }
}
