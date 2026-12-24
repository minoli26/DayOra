package com.dayora.study.assessment.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.domain.AssignmentStatusChange;
import com.dayora.study.assessment.domain.AssignmentSubtask;
import com.dayora.study.assessment.domain.Exam;
import com.dayora.study.assessment.domain.ExamTopic;
import com.dayora.study.assessment.event.StudyItemDeletingEvent;
import com.dayora.study.assessment.repository.AssignmentRepository;
import com.dayora.study.assessment.repository.AssignmentStatusChangeRepository;
import com.dayora.study.assessment.repository.AssignmentSubtaskRepository;
import com.dayora.study.assessment.repository.ExamRepository;
import com.dayora.study.assessment.repository.ExamTopicRepository;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Assignments (E10-01, E10-02), exams (E10-03), deadline countdowns (E10-04) and subtasks (E10-05). */
@Service
public class AssessmentService {

    private final AssignmentRepository assignments;
    private final AssignmentStatusChangeRepository log;
    private final AssignmentSubtaskRepository subtasks;
    private final ExamRepository exams;
    private final ExamTopicRepository topics;
    private final AcademicService academic;
    private final AppClock clock;
    private final ApplicationEventPublisher events;

    public AssessmentService(AssignmentRepository assignments, AssignmentStatusChangeRepository log,
                             AssignmentSubtaskRepository subtasks, ExamRepository exams, ExamTopicRepository topics,
                             AcademicService academic, AppClock clock, ApplicationEventPublisher events) {
        this.assignments = assignments;
        this.log = log;
        this.subtasks = subtasks;
        this.exams = exams;
        this.topics = topics;
        this.academic = academic;
        this.clock = clock;
        this.events = events;
    }

    // ---------- DTOs ----------

    public record AssignmentRequest(@NotNull UUID moduleId, @NotBlank @Size(max = 150) String title,
                                    @Size(max = 5000) String description, @NotNull Instant dueAt,
                                    @DecimalMin("0") @DecimalMax("100") BigDecimal weight,
                                    @DecimalMin("0") @DecimalMax("999") BigDecimal effortHours,
                                    @Min(1) @Max(5) Integer difficulty) {
    }

    public record StatusRequest(@NotNull Assignment.Status status) {
    }

    public record GradeRequest(@NotNull @DecimalMin("0") BigDecimal marks, @DecimalMin("0.01") BigDecimal maxMarks,
                               @Size(max = 5000) String feedback) {
    }

    public record SubtaskRequest(@NotBlank @Size(max = 200) String title, Boolean done) {
    }

    public record ExamRequest(@NotNull UUID moduleId, @NotBlank @Size(max = 150) String title, Exam.Type examType,
                              @NotNull Instant startsAt, @Min(5) @Max(600) Integer durationMinutes,
                              @Size(max = 120) String venue, @DecimalMin("0") @DecimalMax("100") BigDecimal weight,
                              @Size(max = 5000) String notes, List<@NotBlank @Size(max = 200) String> topics) {
    }

    public record ExamResultRequest(@NotNull @DecimalMin("0") BigDecimal marks, @DecimalMin("0.01") BigDecimal maxMarks) {
    }

    public record TopicRequest(@NotBlank @Size(max = 200) String title, Boolean covered) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record SubtaskDto(UUID id, String title, boolean done, int sortOrder) {
    }

    public record StatusChangeDto(Assignment.Status from, Assignment.Status to, Instant at) {
    }

    public record AssignmentDto(UUID id, ModuleTag module, String title, String description, Instant dueAt,
                                BigDecimal weight, BigDecimal effortHours, int difficulty, Assignment.Status status,
                                Instant submittedAt, BigDecimal marks, BigDecimal maxMarks, BigDecimal percent,
                                String feedback, Instant gradedAt, Countdown.Urgency urgency, String countdown,
                                int subtasksDone, int subtasksTotal, int progress, List<SubtaskDto> subtasks) {
    }

    public record TopicDto(UUID id, String title, boolean covered) {
    }

    public record ExamDto(UUID id, ModuleTag module, String title, Exam.Type examType, Instant startsAt,
                          int durationMinutes, String venue, BigDecimal weight, BigDecimal marks, BigDecimal maxMarks,
                          BigDecimal percent, String notes, Countdown.Urgency urgency, String countdown,
                          int topicsCovered, int topicsTotal, int readiness, List<TopicDto> topics) {
    }

    public record DeadlineDto(String kind, UUID id, String title, ModuleTag module, Instant dueAt,
                              Countdown.Urgency urgency, String countdown, BigDecimal weight, int progress) {
    }

    /** A graded assignment or exam, used by module progress and GPA (E14). */
    public record ScoreDto(String kind, UUID id, UUID moduleId, String title, Instant date, BigDecimal percent,
                           BigDecimal weight) {
    }

    // ---------- assignments ----------

    @Transactional(readOnly = true)
    public List<AssignmentDto> listAssignments(UUID userId, UUID moduleId, Assignment.Status status) {
        List<Assignment> list = moduleId == null ? assignments.findByUserIdOrderByDueAtAsc(userId)
                : assignments.findByUserIdAndModuleIdOrderByDueAtAsc(userId, moduleId);
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        Map<UUID, List<AssignmentSubtask>> steps = subtasks.findByAssignmentIdIn(list.stream().map(Assignment::getId)
                .toList()).stream().collect(Collectors.groupingBy(AssignmentSubtask::getAssignmentId));
        return list.stream().filter(a -> status == null || a.getStatus() == status)
                .map(a -> toDto(a, mods.get(a.getModuleId()), steps.getOrDefault(a.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public AssignmentDto getAssignment(UUID userId, UUID id) {
        return toDto(assignment(userId, id));
    }

    @Transactional
    public AssignmentDto createAssignment(UUID userId, AssignmentRequest req) {
        academic.requireModule(userId, req.moduleId());
        Assignment a = new Assignment();
        a.setUserId(userId);
        apply(a, req);
        assignments.save(a);
        record(a, null, Assignment.Status.NOT_STARTED);
        return toDto(a);
    }

    @Transactional
    public AssignmentDto updateAssignment(UUID userId, UUID id, AssignmentRequest req) {
        Assignment a = assignment(userId, id);
        academic.requireModule(userId, req.moduleId());
        apply(a, req);
        return toDto(a);
    }

    @Transactional
    public void deleteAssignment(UUID userId, UUID id) {
        Assignment a = assignment(userId, id);
        events.publishEvent(new StudyItemDeletingEvent(userId, id));
        assignments.delete(a);
    }

    /** Moves between Not started, In progress and Submitted. Grading uses {@link #grade}. */
    @Transactional
    public AssignmentDto changeStatus(UUID userId, UUID id, Assignment.Status to) {
        Assignment a = assignment(userId, id);
        if (to == Assignment.Status.GRADED) {
            throw new BadRequestException("MARKS_REQUIRED", "Enter the marks to mark an assignment as graded");
        }
        if (a.getStatus() == to) {
            return toDto(a);
        }
        Assignment.Status from = a.getStatus();
        a.setStatus(to);
        a.setSubmittedAt(to == Assignment.Status.SUBMITTED ? clock.now() : null);
        if (from == Assignment.Status.GRADED) {
            a.setMarks(null);
            a.setFeedback(null);
            a.setGradedAt(null);
        }
        record(a, from, to);
        return toDto(a);
    }

    @Transactional
    public AssignmentDto grade(UUID userId, UUID id, GradeRequest req) {
        Assignment a = assignment(userId, id);
        BigDecimal max = req.maxMarks() == null ? a.getMaxMarks() : req.maxMarks();
        if (req.marks().compareTo(max) > 0) {
            throw new BadRequestException("MARKS_TOO_HIGH", "Marks cannot be more than " + max.stripTrailingZeros()
                    .toPlainString());
        }
        Assignment.Status from = a.getStatus();
        a.setMarks(req.marks());
        a.setMaxMarks(max);
        a.setFeedback(req.feedback() == null || req.feedback().isBlank() ? null : req.feedback().trim());
        a.setGradedAt(clock.now());
        if (a.getSubmittedAt() == null) {
            a.setSubmittedAt(clock.now());
        }
        a.setStatus(Assignment.Status.GRADED);
        if (from != Assignment.Status.GRADED) {
            record(a, from, Assignment.Status.GRADED);
        }
        return toDto(a);
    }

    @Transactional(readOnly = true)
    public List<StatusChangeDto> history(UUID userId, UUID id) {
        return log.findByAssignmentIdOrderByChangedAtAsc(assignment(userId, id).getId()).stream()
                .map(c -> new StatusChangeDto(c.getFromStatus(), c.getToStatus(), c.getChangedAt())).toList();
    }

    // ---------- subtasks (E10-05) ----------

    @Transactional
    public AssignmentDto addSubtask(UUID userId, UUID assignmentId, SubtaskRequest req) {
        Assignment a = assignment(userId, assignmentId);
        int next = subtasks.findByAssignmentIdOrderBySortOrderAscCreatedAtAsc(a.getId()).size();
        AssignmentSubtask s = new AssignmentSubtask();
        s.setUserId(userId);
        s.setAssignmentId(a.getId());
        s.setTitle(req.title().trim());
        s.setDone(Boolean.TRUE.equals(req.done()));
        s.setSortOrder(next);
        subtasks.saveAndFlush(s);
        autoStart(a);
        return toDto(a);
    }

    @Transactional
    public AssignmentDto updateSubtask(UUID userId, UUID subtaskId, SubtaskRequest req) {
        AssignmentSubtask s = subtasks.findByIdAndUserId(subtaskId, userId)
                .orElseThrow(() -> new NotFoundException("Subtask"));
        s.setTitle(req.title().trim());
        if (req.done() != null) {
            s.setDone(req.done());
        }
        subtasks.saveAndFlush(s);
        Assignment a = assignment(userId, s.getAssignmentId());
        autoStart(a);
        return toDto(a);
    }

    @Transactional
    public AssignmentDto deleteSubtask(UUID userId, UUID subtaskId) {
        AssignmentSubtask s = subtasks.findByIdAndUserId(subtaskId, userId)
                .orElseThrow(() -> new NotFoundException("Subtask"));
        subtasks.delete(s);
        subtasks.flush();
        return toDto(assignment(userId, s.getAssignmentId()));
    }

    /** Ticking the first step of a not-started assignment moves it to In progress. */
    private void autoStart(Assignment a) {
        boolean anyDone = subtasks.findByAssignmentIdOrderBySortOrderAscCreatedAtAsc(a.getId()).stream()
                .anyMatch(AssignmentSubtask::isDone);
        if (anyDone && a.getStatus() == Assignment.Status.NOT_STARTED) {
            a.setStatus(Assignment.Status.IN_PROGRESS);
            record(a, Assignment.Status.NOT_STARTED, Assignment.Status.IN_PROGRESS);
        }
    }

    // ---------- exams (E10-03) ----------

    @Transactional(readOnly = true)
    public List<ExamDto> listExams(UUID userId, UUID moduleId) {
        List<Exam> list = moduleId == null ? exams.findByUserIdOrderByStartsAtAsc(userId)
                : exams.findByUserIdAndModuleIdOrderByStartsAtAsc(userId, moduleId);
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        Map<UUID, List<ExamTopic>> byExam = topics.findByExamIdIn(list.stream().map(Exam::getId).toList()).stream()
                .collect(Collectors.groupingBy(ExamTopic::getExamId));
        return list.stream().map(e -> toDto(e, mods.get(e.getModuleId()), byExam.getOrDefault(e.getId(), List.of())))
                .toList();
    }

    @Transactional
    public ExamDto createExam(UUID userId, ExamRequest req) {
        academic.requireModule(userId, req.moduleId());
        Exam e = new Exam();
        e.setUserId(userId);
        apply(e, req);
        exams.saveAndFlush(e);
        if (req.topics() != null) {
            int i = 0;
            for (String t : req.topics()) {
                topics.save(topic(userId, e.getId(), t, i++));
            }
            topics.flush();
        }
        return toDto(e);
    }

    @Transactional
    public ExamDto updateExam(UUID userId, UUID id, ExamRequest req) {
        Exam e = exam(userId, id);
        academic.requireModule(userId, req.moduleId());
        apply(e, req);
        return toDto(e);
    }

    @Transactional
    public ExamDto recordResult(UUID userId, UUID id, ExamResultRequest req) {
        Exam e = exam(userId, id);
        BigDecimal max = req.maxMarks() == null ? e.getMaxMarks() : req.maxMarks();
        if (req.marks().compareTo(max) > 0) {
            throw new BadRequestException("MARKS_TOO_HIGH", "Marks cannot be more than the maximum");
        }
        e.setMarks(req.marks());
        e.setMaxMarks(max);
        return toDto(e);
    }

    @Transactional
    public void deleteExam(UUID userId, UUID id) {
        Exam e = exam(userId, id);
        events.publishEvent(new StudyItemDeletingEvent(userId, id));
        exams.delete(e);
    }

    @Transactional
    public ExamDto addTopic(UUID userId, UUID examId, TopicRequest req) {
        Exam e = exam(userId, examId);
        ExamTopic t = topic(userId, e.getId(), req.title(),
                topics.findByExamIdOrderBySortOrderAscCreatedAtAsc(e.getId()).size());
        t.setCovered(Boolean.TRUE.equals(req.covered()));
        topics.saveAndFlush(t);
        return toDto(e);
    }

    @Transactional
    public ExamDto updateTopic(UUID userId, UUID topicId, TopicRequest req) {
        ExamTopic t = topics.findByIdAndUserId(topicId, userId).orElseThrow(() -> new NotFoundException("Topic"));
        t.setTitle(req.title().trim());
        if (req.covered() != null) {
            t.setCovered(req.covered());
        }
        topics.saveAndFlush(t);
        return toDto(exam(userId, t.getExamId()));
    }

    @Transactional
    public ExamDto deleteTopic(UUID userId, UUID topicId) {
        ExamTopic t = topics.findByIdAndUserId(topicId, userId).orElseThrow(() -> new NotFoundException("Topic"));
        topics.delete(t);
        topics.flush();
        return toDto(exam(userId, t.getExamId()));
    }

    // ---------- deadlines (E10-04) and scores (E14) ----------

    /** Open assignments and upcoming exams in the next {@code days} days, plus anything overdue. */
    @Transactional(readOnly = true)
    public List<DeadlineDto> deadlines(UUID userId, int days) {
        Instant now = clock.now();
        Instant until = now.plus(Duration.ofDays(Math.max(1, Math.min(days, 365))));
        List<DeadlineDto> out = new ArrayList<>();
        for (AssignmentDto a : listAssignments(userId, null, null)) {
            boolean open = a.status() == Assignment.Status.NOT_STARTED || a.status() == Assignment.Status.IN_PROGRESS;
            if (open && a.dueAt().isBefore(until)) {
                out.add(new DeadlineDto("ASSIGNMENT", a.id(), a.title(), a.module(), a.dueAt(), a.urgency(),
                        a.countdown(), a.weight(), a.progress()));
            }
        }
        for (ExamDto e : listExams(userId, null)) {
            if (e.startsAt().isAfter(now) && e.startsAt().isBefore(until)) {
                out.add(new DeadlineDto("EXAM", e.id(), e.title(), e.module(), e.startsAt(), e.urgency(),
                        e.countdown(), e.weight(), e.readiness()));
            }
        }
        out.sort(Comparator.comparing(DeadlineDto::dueAt));
        return out;
    }

    /** Graded assignments and exams with a result, oldest first. */
    @Transactional(readOnly = true)
    public List<ScoreDto> scores(UUID userId, UUID moduleId) {
        List<ScoreDto> out = new ArrayList<>();
        List<Assignment> as = moduleId == null ? assignments.findByUserIdOrderByDueAtAsc(userId)
                : assignments.findByUserIdAndModuleIdOrderByDueAtAsc(userId, moduleId);
        as.stream().filter(a -> a.getStatus() == Assignment.Status.GRADED && a.getMarks() != null)
                .forEach(a -> out.add(new ScoreDto("ASSIGNMENT", a.getId(), a.getModuleId(), a.getTitle(),
                        a.getDueAt(), percent(a.getMarks(), a.getMaxMarks()), a.getWeight())));
        List<Exam> es = moduleId == null ? exams.findByUserIdOrderByStartsAtAsc(userId)
                : exams.findByUserIdAndModuleIdOrderByStartsAtAsc(userId, moduleId);
        es.stream().filter(e -> e.getMarks() != null)
                .forEach(e -> out.add(new ScoreDto("EXAM", e.getId(), e.getModuleId(), e.getTitle(), e.getStartsAt(),
                        percent(e.getMarks(), e.getMaxMarks()), e.getWeight())));
        out.sort(Comparator.comparing(ScoreDto::date));
        return out;
    }

    // ---------- helpers ----------

    private void record(Assignment a, Assignment.Status from, Assignment.Status to) {
        AssignmentStatusChange c = new AssignmentStatusChange();
        c.setUserId(a.getUserId());
        c.setAssignmentId(a.getId());
        c.setFromStatus(from);
        c.setToStatus(to);
        c.setChangedAt(clock.now());
        log.save(c);
    }

    private static ExamTopic topic(UUID userId, UUID examId, String title, int order) {
        ExamTopic t = new ExamTopic();
        t.setUserId(userId);
        t.setExamId(examId);
        t.setTitle(title.trim());
        t.setSortOrder(order);
        return t;
    }

    private static void apply(Assignment a, AssignmentRequest req) {
        a.setModuleId(req.moduleId());
        a.setTitle(req.title().trim());
        a.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        a.setDueAt(req.dueAt());
        a.setWeight(req.weight() == null ? BigDecimal.ZERO : req.weight());
        a.setEffortHours(req.effortHours());
        a.setDifficulty((short) (req.difficulty() == null ? 3 : req.difficulty()));
    }

    private static void apply(Exam e, ExamRequest req) {
        e.setModuleId(req.moduleId());
        e.setTitle(req.title().trim());
        e.setExamType(req.examType() == null ? Exam.Type.FINAL : req.examType());
        e.setStartsAt(req.startsAt());
        e.setDurationMinutes(req.durationMinutes() == null ? 120 : req.durationMinutes());
        e.setVenue(req.venue() == null || req.venue().isBlank() ? null : req.venue().trim());
        e.setWeight(req.weight() == null ? BigDecimal.ZERO : req.weight());
        e.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
    }

    static BigDecimal percent(BigDecimal marks, BigDecimal max) {
        if (marks == null || max == null || max.signum() == 0) {
            return null;
        }
        return marks.multiply(BigDecimal.valueOf(100)).divide(max, 1, RoundingMode.HALF_UP);
    }

    private Assignment assignment(UUID userId, UUID id) {
        return assignments.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Assignment"));
    }

    private Exam exam(UUID userId, UUID id) {
        return exams.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Exam"));
    }

    private static ModuleTag tag(ModuleRef m) {
        return m == null ? null : new ModuleTag(m.id(), m.code(), m.name(), m.color());
    }

    private AssignmentDto toDto(Assignment a) {
        return toDto(a, academic.moduleRefs(a.getUserId()).get(a.getModuleId()),
                subtasks.findByAssignmentIdOrderBySortOrderAscCreatedAtAsc(a.getId()));
    }

    private AssignmentDto toDto(Assignment a, ModuleRef m, List<AssignmentSubtask> steps) {
        List<AssignmentSubtask> sorted = steps.stream()
                .sorted(Comparator.comparingInt(AssignmentSubtask::getSortOrder)).toList();
        int done = (int) sorted.stream().filter(AssignmentSubtask::isDone).count();
        Instant now = clock.now();
        boolean open = a.getStatus() == Assignment.Status.NOT_STARTED || a.getStatus() == Assignment.Status.IN_PROGRESS;
        int progress = switch (a.getStatus()) {
            case SUBMITTED, GRADED -> 100;
            default -> Countdown.percent(done, sorted.size());
        };
        return new AssignmentDto(a.getId(), tag(m), a.getTitle(), a.getDescription(), a.getDueAt(), a.getWeight(),
                a.getEffortHours(), a.getDifficulty(), a.getStatus(), a.getSubmittedAt(), a.getMarks(), a.getMaxMarks(),
                percent(a.getMarks(), a.getMaxMarks()), a.getFeedback(), a.getGradedAt(),
                open ? Countdown.urgency(now, a.getDueAt()) : null, open ? Countdown.text(now, a.getDueAt()) : null,
                done, sorted.size(), progress,
                sorted.stream().map(s -> new SubtaskDto(s.getId(), s.getTitle(), s.isDone(), s.getSortOrder())).toList());
    }

    private ExamDto toDto(Exam e) {
        return toDto(e, academic.moduleRefs(e.getUserId()).get(e.getModuleId()),
                topics.findByExamIdOrderBySortOrderAscCreatedAtAsc(e.getId()));
    }

    private ExamDto toDto(Exam e, ModuleRef m, List<ExamTopic> list) {
        List<ExamTopic> sorted = list.stream().sorted(Comparator.comparingInt(ExamTopic::getSortOrder)).toList();
        int covered = (int) sorted.stream().filter(ExamTopic::isCovered).count();
        Instant now = clock.now();
        boolean upcoming = e.getStartsAt().isAfter(now);
        return new ExamDto(e.getId(), tag(m), e.getTitle(), e.getExamType(), e.getStartsAt(), e.getDurationMinutes(),
                e.getVenue(), e.getWeight(), e.getMarks(), e.getMaxMarks(), percent(e.getMarks(), e.getMaxMarks()),
                e.getNotes(), upcoming ? Countdown.urgency(now, e.getStartsAt()) : null,
                upcoming ? Countdown.text(now, e.getStartsAt()) : null, covered, sorted.size(),
                Countdown.percent(covered, sorted.size()),
                sorted.stream().map(t -> new TopicDto(t.getId(), t.getTitle(), t.isCovered())).toList());
    }
}
