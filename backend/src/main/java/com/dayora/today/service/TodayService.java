package com.dayora.today.service;

import com.dayora.auth.domain.UserProfile.Area;
import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.service.CalendarService;
import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.spi.TodaySmartSource;
import com.dayora.common.spi.TodaySmartSource.SmartCard;
import com.dayora.common.time.AppClock;
import com.dayora.personal.service.PersonalTaskService;
import com.dayora.personal.service.RoutineService;
import com.dayora.personal.service.RoutineService.InstanceDto;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.session.domain.StudyLog;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.service.StudyService;
import com.dayora.study.session.service.StudyService.LogRequest;
import com.dayora.study.session.service.StudyService.SessionDto;
import com.dayora.today.domain.TodayPin;
import com.dayora.today.repository.TodayPinRepository;
import com.dayora.work.task.service.WorkTaskService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The Today page (E20): one request returns the day's timeline, the top priorities, what is due in the next
 * 7 days and the smart cards. It reads several modules, so {@link #today} must not run in a transaction.
 */
@Service
public class TodayService {

    private static final Logger log = LoggerFactory.getLogger(TodayService.class);

    public static final int TOP = 3;
    static final int UPCOMING_DAYS = 7;
    /** How far ahead exams and assignments are considered for the priorities. */
    static final int PRIORITY_DAYS = 14;
    private static final Set<SourceType> COMPLETABLE = EnumSet.of(SourceType.WORK_TASK, SourceType.PERSONAL_TASK,
            SourceType.ASSIGNMENT, SourceType.ROUTINE, SourceType.STUDY_SESSION);

    private final CalendarService calendar;
    private final CommitmentCollector collector;
    private final TodayPinRepository pins;
    private final List<TodaySmartSource> smartSources;
    private final WorkTaskService workTasks;
    private final PersonalTaskService personalTasks;
    private final RoutineService routines;
    private final AssessmentService assessments;
    private final StudyService study;
    private final ApplicationEventPublisher publisher;
    private final AppClock clock;

    public TodayService(CalendarService calendar, CommitmentCollector collector, TodayPinRepository pins,
                        List<TodaySmartSource> smartSources, WorkTaskService workTasks,
                        PersonalTaskService personalTasks, RoutineService routines, AssessmentService assessments,
                        StudyService study, ApplicationEventPublisher publisher, AppClock clock) {
        this.calendar = calendar;
        this.collector = collector;
        this.pins = pins;
        this.smartSources = smartSources.stream().sorted(Comparator.comparingInt(TodaySmartSource::order)).toList();
        this.workTasks = workTasks;
        this.personalTasks = personalTasks;
        this.routines = routines;
        this.assessments = assessments;
        this.study = study;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * @param completable can be ticked off right on the timeline
     * @param timer       a work timer can be started for it
     */
    public record TimelineItem(CalendarItem item, boolean done, boolean completable, boolean timer) {
    }

    public record PriorityDto(Commitment item, int score, boolean pinned, boolean overdue, String reason) {
    }

    public record UpcomingItem(Commitment item, LocalDate date, boolean overdue, String when) {
    }

    public record UpcomingDto(int days, BigDecimal totalToPay, List<UpcomingItem> items) {
    }

    public record TodayDto(LocalDate date, List<TimelineItem> timeline, List<PriorityDto> priorities,
                           UpcomingDto upcoming, List<SmartCard> smart) {
    }

    public record PinRequest(@NotBlank @Size(max = 80) String itemId, boolean pinned) {
    }

    public record CompleteRequest(@NotBlank @Size(max = 80) String itemId, boolean done) {
    }

    public TodayDto today(UUID userId) {
        List<Commitment> open = collector.open(userId, PRIORITY_DAYS);
        return new TodayDto(clock.today(), timeline(userId), priorities(userId, open), upcoming(open), smart(userId));
    }

    // ------------------------------------------------------------------ timeline (E20-01)

    private List<TimelineItem> timeline(UUID userId) {
        LocalDate today = clock.today();
        Instant from = clock.startOfDay(today);
        Instant to = clock.startOfDay(today.plusDays(1));
        Set<Area> areas = collector.areas(userId);
        Map<UUID, InstanceDto> routineDays = routineDays(userId, areas);
        return calendar.events(userId, today, today, false).stream()
                .filter(i -> i.start().isBefore(to)
                        && (i.end().isAfter(from) || i.start().equals(i.end()) && !i.start().isBefore(from)))
                .filter(i -> CommitmentCollector.visible(i.category(), areas))
                .sorted(Comparator.comparing((CalendarItem i) -> !i.allDay()).thenComparing(CalendarItem::start)
                        .thenComparing(CalendarItem::end))
                .map(i -> timelineItem(i, routineDays.get(i.sourceId()))).toList();
    }

    private static TimelineItem timelineItem(CalendarItem i, InstanceDto routine) {
        boolean done = switch (i.sourceType()) {
            case ROUTINE -> routine != null && routine.done();
            case STUDY_SESSION -> StudySession.Status.DONE.name().equals(i.detail());
            case BILL -> "PAID".equals(i.detail());
            case INCOME -> "RECEIVED".equals(i.detail());
            default -> false;
        };
        boolean completable = COMPLETABLE.contains(i.sourceType())
                && !(i.sourceType() == SourceType.ROUTINE && routine == null)
                && !(i.sourceType() == SourceType.STUDY_SESSION && done);
        boolean timer = i.sourceType() == SourceType.WORK_TASK || i.sourceType() == SourceType.MEETING;
        return new TimelineItem(i, done, completable, timer);
    }

    private Map<UUID, InstanceDto> routineDays(UUID userId, Set<Area> areas) {
        if (!areas.contains(Area.PERSONAL)) {
            return Map.of();
        }
        try {
            return routines.day(userId, clock.today()).stream()
                    .collect(Collectors.toMap(InstanceDto::routineId, i -> i, (a, b) -> a));
        } catch (RuntimeException ex) {
            log.warn("Could not read today's routines: {}", ex.toString());
            return Map.of();
        }
    }

    /** Ticks an item off (or back on) from the dashboard, through the module that owns it. */
    @Transactional
    public void complete(UUID userId, CompleteRequest req) {
        SourceType type;
        UUID id;
        try {
            String[] parts = req.itemId().split("@")[0].split(":");
            type = SourceType.valueOf(parts[0]);
            id = UUID.fromString(parts[1]);
        } catch (RuntimeException ex) {
            throw new BadRequestException("BAD_ITEM_ID", "Unknown item.");
        }
        switch (type) {
            case WORK_TASK -> workTasks.setDone(userId, id, req.done());
            case PERSONAL_TASK -> personalTasks.setDone(userId, id, req.done());
            case ASSIGNMENT -> assessments.changeStatus(userId, id,
                    req.done() ? Assignment.Status.SUBMITTED : Assignment.Status.IN_PROGRESS);
            case ROUTINE -> {
                InstanceDto day = routines.day(userId, clock.today()).stream().filter(r -> r.routineId().equals(id))
                        .findFirst().orElseThrow(() -> new NotFoundException("Routine"));
                day.steps().stream().filter(s -> s.done() != req.done())
                        .forEach(s -> routines.check(userId, day.id(), s.id(), req.done()));
            }
            case STUDY_SESSION -> logSession(userId, id, req.done());
            default -> throw new BadRequestException("NOT_COMPLETABLE", "This item can't be ticked off.");
        }
        publisher.publishEvent(new CalendarChangedEvent(userId));
    }

    /** A finished study session is saved to the study log with its planned length. */
    private void logSession(UUID userId, UUID id, boolean done) {
        if (!done) {
            throw new BadRequestException("NOT_REVERSIBLE", "Delete the entry in your study log to undo this.");
        }
        LocalDate today = clock.today();
        SessionDto s = study.sessions(userId, today.minusDays(1), today).stream().filter(x -> x.id().equals(id))
                .findFirst().orElseThrow(() -> new NotFoundException("Study session"));
        if (s.status() != StudySession.Status.PLANNED) {
            return;
        }
        Instant latestStart = clock.now().minusSeconds(s.plannedMinutes() * 60L);
        study.log(userId, new LogRequest(s.module().id(), s.id(), s.assignmentId(),
                s.plannedStart().isAfter(latestStart) ? latestStart : s.plannedStart(), s.plannedMinutes(),
                StudyLog.Source.MANUAL, 0, null, null));
    }

    // ------------------------------------------------------------------ priorities (E20-03)

    /** Pinned tasks first, then the highest scores, three in total. Bills have their own list. */
    private List<PriorityDto> priorities(UUID userId, List<Commitment> open) {
        Map<String, Commitment> byId = tasks(open);
        List<PriorityDto> out = new ArrayList<>();
        for (TodayPin p : pins.findByUserIdOrderByCreatedAtAsc(userId)) {
            Commitment c = byId.remove(p.getItemId());
            if (c != null) {
                out.add(priority(c, true));
            }
        }
        byId.values().stream().map(c -> priority(c, false)).sorted(BY_SCORE)
                .limit(Math.max(0, TOP - out.size())).forEach(out::add);
        return out;
    }

    private static final Comparator<PriorityDto> BY_SCORE = Comparator.comparingInt(PriorityDto::score).reversed()
            .thenComparing(p -> p.item().dueAt(), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(p -> p.item().id());

    private static Map<String, Commitment> tasks(List<Commitment> open) {
        return open.stream().filter(c -> c.type() != SourceType.BILL)
                .collect(Collectors.toMap(Commitment::id, c -> c, (a, b) -> a, LinkedHashMap::new));
    }

    private PriorityDto priority(Commitment c, boolean pinned) {
        Instant now = clock.now();
        Instant due = PriorityMath.effectiveDue(c.dueAt(), c.timed(), clock.zone());
        int score = PriorityMath.score(PriorityMath.urgency(due, now), c.importance());
        String reason = (pinned ? "Pinned by you · " : "")
                + PriorityMath.dueText(c.dueAt(), c.timed(), now, clock.zone()) + " · " + c.importanceLabel();
        return new PriorityDto(c, score, pinned, due != null && due.isBefore(now), reason);
    }

    public void pin(UUID userId, PinRequest req) {
        List<TodayPin> current = pins.findByUserIdOrderByCreatedAtAsc(userId);
        if (!req.pinned()) {
            current.stream().filter(p -> p.getItemId().equals(req.itemId())).forEach(pins::delete);
            return;
        }
        if (current.stream().anyMatch(p -> p.getItemId().equals(req.itemId()))) {
            return;
        }
        Set<String> open = tasks(collector.open(userId, PRIORITY_DAYS)).keySet();
        if (!open.contains(req.itemId())) {
            throw new NotFoundException("Open task");
        }
        // pins of finished tasks don't count
        if (current.stream().filter(p -> open.contains(p.getItemId())).count() >= TOP) {
            throw new BadRequestException("TOO_MANY_PINS", "You can pin up to " + TOP + " tasks. Unpin one first.");
        }
        TodayPin p = new TodayPin();
        p.setUserId(userId);
        p.setItemId(req.itemId());
        pins.save(p);
    }

    /** Open tasks the user can choose from when pinning, most important first. */
    public List<PriorityDto> candidates(UUID userId) {
        Set<String> pinned = pins.findByUserIdOrderByCreatedAtAsc(userId).stream().map(TodayPin::getItemId)
                .collect(Collectors.toSet());
        return tasks(collector.open(userId, PRIORITY_DAYS)).values().stream()
                .map(c -> priority(c, pinned.contains(c.id()))).sorted(BY_SCORE).limit(50).toList();
    }

    // ------------------------------------------------------------------ next 7 days (E20-04)

    private UpcomingDto upcoming(List<Commitment> open) {
        Instant now = clock.now();
        Instant until = clock.startOfDay(clock.today().plusDays(UPCOMING_DAYS + 1L));
        List<UpcomingItem> items = open.stream().filter(c -> c.dueAt() != null && c.dueAt().isBefore(until))
                .sorted(Comparator.comparing(Commitment::dueAt).thenComparing(Commitment::id))
                .map(c -> new UpcomingItem(c, clock.toLocalDate(c.dueAt()),
                        PriorityMath.effectiveDue(c.dueAt(), c.timed(), clock.zone()).isBefore(now),
                        PriorityMath.dueText(c.dueAt(), c.timed(), now, clock.zone()))).toList();
        BigDecimal toPay = items.stream().map(i -> Money.nz(i.item().cost())).reduce(Money.ZERO, BigDecimal::add);
        return new UpcomingDto(UPCOMING_DAYS, toPay, items);
    }

    // ------------------------------------------------------------------ smart cards (E20-05)

    private List<SmartCard> smart(UUID userId) {
        List<SmartCard> out = new ArrayList<>();
        for (TodaySmartSource s : smartSources) {
            try {
                out.addAll(s.cards(userId));
            } catch (RuntimeException ex) {
                log.warn("Smart card {} failed: {}", s.getClass().getSimpleName(), ex.toString());
            }
        }
        return out;
    }
}
