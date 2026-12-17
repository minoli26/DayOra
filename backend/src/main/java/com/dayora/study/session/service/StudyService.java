package com.dayora.study.session.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ClassDto;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.assessment.repository.AssignmentRepository;
import com.dayora.study.session.domain.StudyLog;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.repository.StudyLogRepository;
import com.dayora.study.session.repository.StudySessionRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Planned sessions (E11-01), Pomodoro / manual logs (E11-02, E11-03) and study statistics (E11-04). */
@Service
public class StudyService {

    private final StudySessionRepository sessions;
    private final StudyLogRepository logs;
    private final AssignmentRepository assignments;
    private final AcademicService academic;
    private final AppClock clock;

    public StudyService(StudySessionRepository sessions, StudyLogRepository logs, AssignmentRepository assignments,
                        AcademicService academic, AppClock clock) {
        this.sessions = sessions;
        this.logs = logs;
        this.assignments = assignments;
        this.academic = academic;
        this.clock = clock;
    }

    // ---------- DTOs ----------

    public record SessionRequest(@NotNull UUID moduleId, UUID assignmentId, @Size(max = 150) String title,
                                 @NotNull Instant plannedStart, @NotNull @Min(5) @Max(720) Integer plannedMinutes,
                                 @Size(max = 2000) String notes) {
    }

    public record LogRequest(@NotNull UUID moduleId, UUID sessionId, UUID assignmentId, @NotNull Instant startedAt,
                             @NotNull @Min(1) @Max(720) Integer durationMinutes, StudyLog.Source source,
                             @Min(0) @Max(50) Integer pomodoros, @Min(1) @Max(5) Integer focusRating,
                             @Size(max = 2000) String notes) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record SessionDto(UUID id, ModuleTag module, UUID assignmentId, String title, Instant plannedStart,
                             Instant plannedEnd, int plannedMinutes, StudySession.Status status, String notes,
                             int loggedMinutes) {
    }

    public record LogDto(UUID id, ModuleTag module, UUID sessionId, UUID assignmentId, Instant startedAt,
                         int durationMinutes, StudyLog.Source source, int pomodoros, Integer focusRating,
                         String notes) {
    }

    public record ModuleStat(ModuleTag module, long plannedMinutes, long actualMinutes, int completion) {
    }

    public record WeekStat(LocalDate weekStart, long plannedMinutes, long actualMinutes) {
    }

    public record StatsDto(LocalDate from, LocalDate to, long plannedMinutes, long actualMinutes, int completion,
                           int sessionsLogged, int pomodoros, Double averageFocus, int streakDays,
                           List<ModuleStat> modules, List<WeekStat> weeks) {
    }

    // ---------- planned sessions ----------

    @Transactional(readOnly = true)
    public List<SessionDto> sessions(UUID userId, LocalDate from, LocalDate to) {
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        List<StudySession> list = sessions.findByUserIdAndPlannedStartBetweenOrderByPlannedStartAsc(userId,
                clock.startOfDay(from), clock.startOfDay(to.plusDays(1)));
        Map<UUID, Integer> logged = loggedBySession(userId, from.minusDays(1), to.plusDays(2));
        return list.stream().map(s -> toDto(s, mods.get(s.getModuleId()), logged.getOrDefault(s.getId(), 0))).toList();
    }

    @Transactional
    public SessionDto plan(UUID userId, SessionRequest req) {
        StudySession s = new StudySession();
        s.setUserId(userId);
        apply(userId, s, req);
        sessions.save(s);
        return toDto(s, academic.moduleRefs(userId).get(s.getModuleId()), 0);
    }

    @Transactional
    public SessionDto update(UUID userId, UUID id, SessionRequest req) {
        StudySession s = session(userId, id);
        apply(userId, s, req);
        return toDto(s, academic.moduleRefs(userId).get(s.getModuleId()), 0);
    }

    @Transactional
    public SessionDto skip(UUID userId, UUID id) {
        StudySession s = session(userId, id);
        s.setStatus(StudySession.Status.SKIPPED);
        return toDto(s, academic.moduleRefs(userId).get(s.getModuleId()), 0);
    }

    @Transactional
    public void deleteSession(UUID userId, UUID id) {
        sessions.delete(session(userId, id));
    }

    // ---------- logs ----------

    @Transactional(readOnly = true)
    public List<LogDto> logs(UUID userId, LocalDate from, LocalDate to, UUID moduleId) {
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        List<StudyLog> list = moduleId != null ? logs.findByUserIdAndModuleIdOrderByStartedAtDesc(userId, moduleId)
                : logs.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId, clock.startOfDay(from),
                clock.startOfDay(to.plusDays(1)));
        return list.stream().map(l -> toDto(l, mods.get(l.getModuleId()))).toList();
    }

    @Transactional
    public LogDto log(UUID userId, LogRequest req) {
        StudyLog l = new StudyLog();
        l.setUserId(userId);
        apply(userId, l, req);
        logs.save(l);
        if (l.getSessionId() != null) {
            session(userId, l.getSessionId()).setStatus(StudySession.Status.DONE);
        }
        return toDto(l, academic.moduleRefs(userId).get(l.getModuleId()));
    }

    @Transactional
    public LogDto updateLog(UUID userId, UUID id, LogRequest req) {
        StudyLog l = logs.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Study log"));
        apply(userId, l, req);
        return toDto(l, academic.moduleRefs(userId).get(l.getModuleId()));
    }

    @Transactional
    public void deleteLog(UUID userId, UUID id) {
        logs.delete(logs.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Study log")));
    }

    // ---------- statistics (E11-04) ----------

    @Transactional(readOnly = true)
    public StatsDto stats(UUID userId, int weeks) {
        int w = Math.max(1, Math.min(weeks, 26));
        LocalDate today = clock.today();
        LocalDate from = StudyMath.weekStart(today).minusWeeks(w - 1L);
        LocalDate to = StudyMath.weekStart(today).plusDays(6);
        Instant start = clock.startOfDay(from);
        Instant end = clock.startOfDay(to.plusDays(1));
        List<StudyLog> logged = logs.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId, start, end);
        List<StudySession> planned = sessions.findByUserIdAndPlannedStartBetweenOrderByPlannedStartAsc(userId, start,
                end).stream().filter(s -> s.getStatus() != StudySession.Status.SKIPPED).toList();
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);

        Map<UUID, long[]> byModule = new LinkedHashMap<>();
        planned.forEach(s -> byModule.computeIfAbsent(s.getModuleId(), k -> new long[2])[0] += s.getPlannedMinutes());
        logged.forEach(l -> byModule.computeIfAbsent(l.getModuleId(), k -> new long[2])[1] += l.getDurationMinutes());
        List<ModuleStat> moduleStats = byModule.entrySet().stream()
                .map(e -> new ModuleStat(tag(mods.get(e.getKey())), e.getValue()[0], e.getValue()[1],
                        StudyMath.completion(e.getValue()[0], e.getValue()[1])))
                .sorted(Comparator.comparingLong(ModuleStat::actualMinutes).reversed()).toList();

        Map<LocalDate, long[]> byWeek = new LinkedHashMap<>();
        for (int i = 0; i < w; i++) {
            byWeek.put(from.plusWeeks(i), new long[2]);
        }
        planned.forEach(s -> byWeek.get(StudyMath.weekStart(clock.toLocalDate(s.getPlannedStart())))[0]
                += s.getPlannedMinutes());
        logged.forEach(l -> byWeek.get(StudyMath.weekStart(clock.toLocalDate(l.getStartedAt())))[1]
                += l.getDurationMinutes());
        List<WeekStat> weekStats = byWeek.entrySet().stream()
                .map(e -> new WeekStat(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();

        long plannedTotal = planned.stream().mapToLong(StudySession::getPlannedMinutes).sum();
        long actualTotal = logged.stream().mapToLong(StudyLog::getDurationMinutes).sum();
        Set<LocalDate> days = logs.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId,
                        clock.startOfDay(today.minusDays(400)), clock.startOfDay(today.plusDays(1))).stream()
                .map(l -> clock.toLocalDate(l.getStartedAt())).collect(Collectors.toSet());
        return new StatsDto(from, to, plannedTotal, actualTotal, StudyMath.completion(plannedTotal, actualTotal),
                logged.size(), logged.stream().mapToInt(StudyLog::getPomodoros).sum(),
                StudyMath.averageFocus(logged.stream().map(StudyLog::getFocusRating).toList()),
                StudyMath.streak(days, today), moduleStats, weekStats);
    }

    /** Minutes logged plus minutes still planned between two dates (workload view). */
    @Transactional(readOnly = true)
    public long studyMinutes(UUID userId, LocalDate from, LocalDate to) {
        Instant start = clock.startOfDay(from);
        Instant end = clock.startOfDay(to.plusDays(1));
        long logged = logs.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId, start, end).stream()
                .mapToLong(StudyLog::getDurationMinutes).sum();
        long planned = sessions.findByUserIdAndPlannedStartBetweenOrderByPlannedStartAsc(userId, start, end).stream()
                .filter(s -> s.getStatus() == StudySession.Status.PLANNED).mapToLong(StudySession::getPlannedMinutes)
                .sum();
        return logged + planned;
    }

    /** Minutes logged for one module in the current week (module page). */
    @Transactional(readOnly = true)
    public long minutesThisWeek(UUID userId, UUID moduleId) {
        Instant start = clock.startOfDay(StudyMath.weekStart(clock.today()));
        return logs.findByUserIdAndModuleIdOrderByStartedAtDesc(userId, moduleId).stream()
                .filter(l -> !l.getStartedAt().isBefore(start)).mapToLong(StudyLog::getDurationMinutes).sum();
    }

    @Transactional(readOnly = true)
    public long totalMinutes(UUID userId, UUID moduleId) {
        return logs.findByUserIdAndModuleIdOrderByStartedAtDesc(userId, moduleId).stream()
                .mapToLong(StudyLog::getDurationMinutes).sum();
    }

    // ---------- helpers ----------

    private void apply(UUID userId, StudySession s, SessionRequest req) {
        ModuleRef m = academic.requireModule(userId, req.moduleId());
        requireAssignment(userId, req.assignmentId());
        requireNoClassClash(userId, req.plannedStart(), req.plannedMinutes());
        s.setModuleId(m.id());
        s.setAssignmentId(req.assignmentId());
        s.setTitle(req.title() == null || req.title().isBlank() ? "Study " + m.code() : req.title().trim());
        s.setPlannedStart(req.plannedStart());
        s.setPlannedMinutes(req.plannedMinutes());
        s.setNotes(req.notes());
    }

    private void apply(UUID userId, StudyLog l, LogRequest req) {
        academic.requireModule(userId, req.moduleId());
        requireAssignment(userId, req.assignmentId());
        if (req.sessionId() != null) {
            session(userId, req.sessionId());
        }
        if (req.startedAt().isAfter(clock.now().plus(Duration.ofMinutes(5)))) {
            throw new BadRequestException("FUTURE_LOG", "You cannot log study time in the future");
        }
        l.setModuleId(req.moduleId());
        l.setSessionId(req.sessionId());
        l.setAssignmentId(req.assignmentId());
        l.setStartedAt(req.startedAt());
        l.setDurationMinutes(req.durationMinutes());
        l.setSource(req.source() == null ? StudyLog.Source.MANUAL : req.source());
        l.setPomodoros(req.pomodoros() == null ? 0 : req.pomodoros());
        l.setFocusRating(req.focusRating() == null ? null : req.focusRating().shortValue());
        l.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
    }

    private void requireAssignment(UUID userId, UUID assignmentId) {
        if (assignmentId != null && assignments.findByIdAndUserId(assignmentId, userId).isEmpty()) {
            throw new NotFoundException("Assignment");
        }
    }

    /** Lectures are fixed time: a study session may not overlap one (E09-03). */
    private void requireNoClassClash(UUID userId, Instant start, int minutes) {
        ZonedDateTime s = start.atZone(clock.zone());
        ZonedDateTime e = s.plusMinutes(minutes);
        for (ClassDto c : academic.classes(userId, s.toLocalDate(), e.toLocalDate())) {
            ZonedDateTime cs = c.date().atTime(c.startTime()).atZone(clock.zone());
            ZonedDateTime ce = c.date().atTime(c.endTime()).atZone(clock.zone());
            if (s.isBefore(ce) && cs.isBefore(e)) {
                throw new ConflictException("CLASHES_WITH_CLASS", "This overlaps your " + c.moduleCode() + " "
                        + c.type().name().toLowerCase() + " at " + c.startTime().toString().substring(0, 5));
            }
        }
    }

    private Map<UUID, Integer> loggedBySession(UUID userId, LocalDate from, LocalDate to) {
        return logs.findByUserIdAndStartedAtBetweenOrderByStartedAtDesc(userId, clock.startOfDay(from),
                        clock.startOfDay(to)).stream().filter(l -> l.getSessionId() != null)
                .collect(Collectors.groupingBy(StudyLog::getSessionId,
                        Collectors.summingInt(StudyLog::getDurationMinutes)));
    }

    private StudySession session(UUID userId, UUID id) {
        return sessions.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Study session"));
    }

    private static ModuleTag tag(ModuleRef m) {
        return m == null ? null : new ModuleTag(m.id(), m.code(), m.name(), m.color());
    }

    private SessionDto toDto(StudySession s, ModuleRef m, int logged) {
        return new SessionDto(s.getId(), tag(m), s.getAssignmentId(), s.getTitle(), s.getPlannedStart(),
                s.getPlannedStart().plus(Duration.ofMinutes(s.getPlannedMinutes())), s.getPlannedMinutes(),
                s.getStatus(), s.getNotes(), logged);
    }

    private static LogDto toDto(StudyLog l, ModuleRef m) {
        return new LogDto(l.getId(), tag(m), l.getSessionId(), l.getAssignmentId(), l.getStartedAt(),
                l.getDurationMinutes(), l.getSource(), l.getPomodoros(),
                l.getFocusRating() == null ? null : l.getFocusRating().intValue(), l.getNotes());
    }
}
