package com.dayora.study.planner.service;

import com.dayora.auth.UserDirectory;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.service.CalendarService;
import com.dayora.calendar.service.FreeSlotFinder.Interval;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleRef;
import com.dayora.study.assessment.event.StudyItemDeletingEvent;
import com.dayora.study.planner.domain.PlanBlock;
import com.dayora.study.planner.domain.PlannerSettings;
import com.dayora.study.planner.engine.DeadlineRisk;
import com.dayora.study.planner.engine.GreedyScheduler;
import com.dayora.study.planner.engine.GreedyScheduler.Slot;
import com.dayora.study.planner.engine.Preferences;
import com.dayora.study.planner.engine.StudyItem;
import com.dayora.study.planner.engine.StudyPriority;
import com.dayora.study.planner.repository.PlanBlockRepository;
import com.dayora.study.planner.repository.PlannerSettingsRepository;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.service.StudyService;
import com.dayora.study.session.service.StudyService.SessionDto;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The study plan of a user (E24-02 to E24-06): makes a proposed plan, accepts it into study sessions, lets the user
 * move, lock or remove blocks and re-plans when deadlines, the calendar or missed sessions change things.
 */
@Service
public class PlannerService {

    private static final Logger log = LoggerFactory.getLogger(PlannerService.class);
    static final String NOTE = "Planned by the study planner";

    private final PlanBlockRepository blocks;
    private final PlannerSettingsRepository settingsRepo;
    private final StudyItems studyItems;
    private final CalendarService calendar;
    private final StudyService study;
    private final AcademicService academic;
    private final UserDirectory users;
    private final JdbcTemplate jdbc;
    private final AppClock clock;

    public PlannerService(PlanBlockRepository blocks, PlannerSettingsRepository settingsRepo, StudyItems studyItems,
                          CalendarService calendar, StudyService study, AcademicService academic, UserDirectory users,
                          JdbcTemplate jdbc, AppClock clock) {
        this.users = users;
        this.jdbc = jdbc;
        this.blocks = blocks;
        this.settingsRepo = settingsRepo;
        this.studyItems = studyItems;
        this.calendar = calendar;
        this.study = study;
        this.academic = academic;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ DTOs

    public record SettingsDto(List<Preferences.Window> windows, int maxMinutesPerDay, int blockMinutes,
                              int breakMinutes, int horizonDays, boolean includeWeekends, boolean autoReplan,
                              Instant lastReplanAt, String lastReplanReason) {
    }

    public record SettingsRequest(@NotEmpty List<Preferences.Window> windows,
                                  @NotNull @Min(30) @Max(720) Integer maxMinutesPerDay,
                                  @NotNull @Min(25) @Max(180) Integer blockMinutes,
                                  @NotNull @Min(0) @Max(60) Integer breakMinutes,
                                  @NotNull @Min(1) @Max(28) Integer horizonDays,
                                  boolean includeWeekends, boolean autoReplan) {
    }

    public record BlockDto(UUID id, StudyItem.Kind itemType, UUID itemId, UUID moduleId, String moduleCode,
                           String color, String title, Instant start, Instant end, int minutes,
                           PlanBlock.Status status, boolean locked, UUID sessionId, double priority, double penalty,
                           String reason) {
    }

    /** An item with why it ranks where it does and whether it is at risk. */
    public record ItemDto(StudyItem.Kind kind, UUID id, UUID moduleId, String moduleCode, String color, String title,
                          Instant deadline, double effortHours, int progress, int remainingMinutes,
                          int acceptedMinutes, int proposedMinutes, int unplannedMinutes,
                          StudyPriority.Breakdown priority, DeadlineRisk.Result risk) {
    }

    /** Busy time shown behind the preview. */
    public record BusyDto(String title, Instant start, Instant end, SourceType sourceType) {
    }

    public record PlanView(SettingsDto settings, LocalDate from, LocalDate to, List<BlockDto> blocks,
                           List<ItemDto> items, List<BusyDto> busy, int proposedMinutes, int acceptedMinutes,
                           int missedBlocks) {
    }

    public record MoveRequest(@NotNull Instant start) {
    }

    public record AcceptRequest(List<UUID> ids) {
    }

    /** A block the user places by clicking a free time in the week. */
    public record AddRequest(@NotNull StudyItem.Kind kind, @NotNull UUID itemId, @NotNull Instant start,
                             @Min(15) @Max(240) Integer minutes) {
    }

    public record AcceptResult(int accepted, int skipped, List<String> problems) {
    }

    /** What a re-plan changed. */
    public record ReplanResult(int missed, int moved, int added, boolean accepted, String summary) {
    }

    // ------------------------------------------------------------------ settings (E24-03)

    @Transactional(readOnly = true)
    public SettingsDto settings(UUID userId) {
        return dto(settingsOf(userId));
    }

    @Transactional
    public SettingsDto saveSettings(UUID userId, SettingsRequest req) {
        PlannerSettings s = storedSettings(userId);
        s.setPreferredWindows(req.windows().stream().distinct().map(Enum::name).collect(Collectors.joining(",")));
        s.setMaxMinutesPerDay(req.maxMinutesPerDay());
        s.setBlockMinutes(req.blockMinutes());
        s.setBreakMinutes(req.breakMinutes());
        s.setHorizonDays(req.horizonDays());
        s.setIncludeWeekends(req.includeWeekends());
        s.setAutoReplan(req.autoReplan());
        return dto(s);
    }

    /** The settings, or unsaved defaults when the user never changed them (read paths never write). */
    PlannerSettings settingsOf(UUID userId) {
        return settingsRepo.findById(userId).orElseGet(() -> {
            PlannerSettings s = new PlannerSettings();
            s.setUserId(userId);
            // start from the preferred study time of the profile (E01)
            s.setPreferredWindows(calendarPreferredWindow(userId));
            return s;
        });
    }

    /** The stored settings row, created with the defaults when missing; safe when two requests do it at once. */
    private PlannerSettings storedSettings(UUID userId) {
        jdbc.update("insert into planner_settings (user_id, preferred_windows) values (?, ?) on conflict do nothing",
                userId, calendarPreferredWindow(userId));
        return settingsRepo.findById(userId).orElseThrow();
    }

    private String calendarPreferredWindow(UUID userId) {
        return users.profile(userId).map(p -> p.getPreferredStudyTime()).filter(Objects::nonNull).map(Enum::name)
                .orElse("EVENING");
    }

    static Preferences preferences(PlannerSettings s) {
        return new Preferences(windows(s), s.getMaxMinutesPerDay(), s.getBlockMinutes(), s.getBreakMinutes(),
                s.isIncludeWeekends());
    }

    private static Set<Preferences.Window> windows(PlannerSettings s) {
        Set<Preferences.Window> set = EnumSet.noneOf(Preferences.Window.class);
        Arrays.stream(s.getPreferredWindows().split(",")).map(String::trim).filter(w -> !w.isEmpty())
                .forEach(w -> {
                    try {
                        set.add(Preferences.Window.valueOf(w));
                    } catch (IllegalArgumentException ignored) {
                        // unknown names from an older version are skipped
                    }
                });
        return set.isEmpty() ? EnumSet.of(Preferences.Window.EVENING) : set;
    }

    private static SettingsDto dto(PlannerSettings s) {
        return new SettingsDto(List.copyOf(windows(s)), s.getMaxMinutesPerDay(), s.getBlockMinutes(),
                s.getBreakMinutes(), s.getHorizonDays(), s.isIncludeWeekends(), s.isAutoReplan(),
                s.getLastReplanAt(), s.getLastReplanReason());
    }

    // ------------------------------------------------------------------ view

    @Transactional(readOnly = true)
    public PlanView view(UUID userId) {
        PlannerSettings s = settingsOf(userId);
        LocalDate from = clock.today();
        LocalDate to = from.plusDays(s.getHorizonDays() - 1L);
        Instant now = clock.now();
        Map<UUID, ModuleRef> mods = academic.moduleRefs(userId);
        List<PlanBlock> all = blocks.findByUserIdOrderByStartAt(userId);
        List<PlanBlock> shown = all.stream()
                .filter(b -> !b.getEndAt().isBefore(clock.startOfDay(from)) || b.getStatus() == PlanBlock.Status.MISSED
                        && b.getEndAt().isAfter(now.minus(Duration.ofDays(7))))
                .toList();

        Context ctx = context(userId, s, now);
        Map<UUID, Integer> proposed = new HashMap<>();
        all.stream().filter(b -> b.getStatus() == PlanBlock.Status.PROPOSED)
                .forEach(b -> proposed.merge(b.getItemId(), b.minutes(), Integer::sum));
        List<ItemDto> items = ctx.items.stream().map(i -> {
            int prop = proposed.getOrDefault(i.id(), 0);
            ModuleRef m = mods.get(i.moduleId());
            DeadlineRisk.Result risk = DeadlineRisk.of(i, ctx.riskFree, s.getMaxMinutesPerDay(), s.getBlockMinutes(), now);
            return new ItemDto(i.kind(), i.id(), i.moduleId(), i.moduleCode(), m == null ? null : m.color(), i.title(),
                    i.deadline(), round1(i.effortHours()), i.progress(), i.remainingMinutes(), i.coveredMinutes(), prop,
                    Math.max(0, i.unplannedMinutes() - prop), StudyPriority.of(i, now), risk);
        }).sorted(Comparator.comparing((ItemDto i) -> -i.priority().score())).toList();

        List<BusyDto> busy = calendar.events(userId, from, to, false).stream()
                .filter(CalendarItem::blocking).filter(c -> !isPlannerSession(c, all))
                .map(c -> new BusyDto(c.title(), c.start(), c.end(), c.sourceType())).toList();
        int proposedMinutes = shown.stream().filter(b -> b.getStatus() == PlanBlock.Status.PROPOSED)
                .mapToInt(PlanBlock::minutes).sum();
        int acceptedMinutes = shown.stream().filter(b -> b.getStatus() == PlanBlock.Status.ACCEPTED)
                .filter(b -> b.getEndAt().isAfter(now)).mapToInt(PlanBlock::minutes).sum();
        int missed = (int) shown.stream().filter(b -> b.getStatus() == PlanBlock.Status.MISSED).count();
        return new PlanView(dto(s), from, to, shown.stream().map(b -> dto(b, mods)).toList(), items, busy,
                proposedMinutes, acceptedMinutes, missed);
    }

    private static boolean isPlannerSession(CalendarItem c, List<PlanBlock> all) {
        return c.sourceType() == SourceType.STUDY_SESSION && c.sourceId() != null
                && all.stream().anyMatch(b -> c.sourceId().equals(b.getSessionId()));
    }

    // ------------------------------------------------------------------ plan (E24-02)

    /** Makes a new proposed plan for review; accepted blocks stay. */
    @Transactional
    public ReplanResult generate(UUID userId) {
        return run(userId, "You asked for a new plan", false);
    }

    /**
     * Re-plans (E24-05): marks missed blocks, drops accepted blocks that no longer fit (the item is done or gone,
     * the deadline moved before them, something else now takes that time), and places what is missing. Locked blocks
     * are never moved. Time the user had accepted and lost (missed, or a block that no longer fits) is put back into
     * the calendar at once so the accepted plan stays complete; everything else is proposed for review.
     */
    @Transactional
    public ReplanResult replan(UUID userId, String reason) {
        return run(userId, reason, true);
    }

    private ReplanResult run(UUID userId, String reason, boolean automatic) {
        lock(userId);
        PlannerSettings s = storedSettings(userId);
        Instant now = clock.now();
        // minutes per item that the user had accepted and lost: they are put back into the calendar at once
        Map<UUID, Integer> lost = new HashMap<>();
        int missed = markMissed(userId, now, lost);
        int moved = dropInvalid(userId, now, lost);
        blocks.deleteAll(blocks.findByUserIdAndStatus(userId, PlanBlock.Status.PROPOSED));
        blocks.flush();

        Context ctx = context(userId, s, now);
        GreedyScheduler.Plan plan = GreedyScheduler.plan(ctx.planningItems, ctx.free, ctx.load, preferences(s),
                clock.zone(), now);
        List<PlanBlock> created = new ArrayList<>();
        for (GreedyScheduler.Placed p : plan.blocks()) {
            PlanBlock b = new PlanBlock();
            b.setUserId(userId);
            b.setItemType(p.item().kind());
            b.setItemId(p.item().id());
            b.setModuleId(p.item().moduleId());
            b.setTitle(title(p.item()));
            b.setStartAt(p.start());
            b.setEndAt(p.end());
            b.setPriority(BigDecimal.valueOf(p.priority()).setScale(1, RoundingMode.HALF_UP));
            b.setPenalty(BigDecimal.valueOf(p.penalty()).setScale(2, RoundingMode.HALF_UP));
            b.setReason(p.reason());
            created.add(b);
        }
        blocks.saveAll(created);
        int autoAccepted = 0;
        if (automatic) {
            for (PlanBlock b : created) {
                int left = lost.getOrDefault(b.getItemId(), 0);
                if (left > 0) {
                    acceptOne(userId, b);
                    lost.put(b.getItemId(), left - b.minutes());
                    autoAccepted++;
                }
            }
        }
        String summary = summary(reason, missed, moved, autoAccepted, created.size() - autoAccepted);
        if (automatic) {
            s.setLastReplanAt(now);
            s.setLastReplanReason(summary.length() > 200 ? summary.substring(0, 200) : summary);
        }
        log.debug("Study plan for {}: {}", userId, summary);
        return new ReplanResult(missed, moved, created.size(), autoAccepted > 0, summary);
    }

    private static String summary(String reason, int missed, int moved, int accepted, int proposed) {
        List<String> parts = new ArrayList<>();
        if (missed > 0) {
            parts.add(missed + (missed == 1 ? " missed block" : " missed blocks"));
        }
        if (moved > 0) {
            parts.add(moved + (moved == 1 ? " block no longer fit" : " blocks no longer fit"));
        }
        if (accepted > 0) {
            parts.add(accepted + (accepted == 1 ? " block" : " blocks") + " put back into your calendar");
        }
        parts.add(proposed + (proposed == 1 ? " block" : " blocks") + " proposed");
        return reason + ": " + String.join(", ", parts) + ".";
    }

    static String title(StudyItem item) {
        String prefix = item.kind() == StudyItem.Kind.EXAM ? "Revise: " : "Work on: ";
        String t = prefix + item.title();
        return t.length() > 150 ? t.substring(0, 150) : t;
    }

    /** Accepted blocks in the past whose session was neither done nor logged become missed. */
    private int markMissed(UUID userId, Instant now, Map<UUID, Integer> lost) {
        List<PlanBlock> past = blocks.findByUserIdAndStatus(userId, PlanBlock.Status.ACCEPTED).stream()
                .filter(b -> !b.getEndAt().isAfter(now)).toList();
        if (past.isEmpty()) {
            return 0;
        }
        Map<UUID, SessionDto> sessions = sessions(userId, past);
        int missed = 0;
        for (PlanBlock b : past) {
            SessionDto sd = b.getSessionId() == null ? null : sessions.get(b.getSessionId());
            boolean done = sd != null && (sd.status() == StudySession.Status.DONE || sd.loggedMinutes() > 0);
            if (!done) {
                b.setStatus(PlanBlock.Status.MISSED);
                b.setLocked(false);
                lost.merge(b.getItemId(), b.minutes(), Integer::sum);
                missed++;
            }
        }
        return missed;
    }

    /** Future accepted blocks that are no longer valid are removed with their sessions. */
    private int dropInvalid(UUID userId, Instant now, Map<UUID, Integer> lost) {
        List<PlanBlock> future = blocks.findByUserIdAndStatus(userId, PlanBlock.Status.ACCEPTED).stream()
                .filter(b -> b.getStartAt().isAfter(now)).toList();
        if (future.isEmpty()) {
            return 0;
        }
        Map<UUID, StudyItem> open = studyItems.open(userId).stream()
                .collect(Collectors.toMap(StudyItem::id, Function.identity()));
        Map<UUID, SessionDto> sessions = sessions(userId, future);
        int dropped = 0;
        for (PlanBlock b : future) {
            SessionDto sd = b.getSessionId() == null ? null : sessions.get(b.getSessionId());
            if (sd == null) {
                blocks.delete(b); // the user deleted the session in the study or calendar page
                dropped++;
                continue;
            }
            if (b.isLocked()) {
                continue;
            }
            StudyItem item = open.get(b.getItemId());
            boolean invalid = item == null || b.getEndAt().isAfter(item.deadline())
                    || !conflicts(userId, b.getStartAt(), b.getEndAt(), b.getSessionId()).isEmpty();
            if (invalid) {
                if (item != null) {
                    lost.merge(b.getItemId(), b.minutes(), Integer::sum);
                }
                study.deleteSession(userId, b.getSessionId());
                blocks.delete(b);
                dropped++;
            }
        }
        return dropped;
    }

    private Map<UUID, SessionDto> sessions(UUID userId, Collection<PlanBlock> list) {
        LocalDate from = list.stream().map(b -> clock.toLocalDate(b.getStartAt())).min(Comparator.naturalOrder())
                .orElse(clock.today());
        LocalDate to = list.stream().map(b -> clock.toLocalDate(b.getStartAt())).max(Comparator.naturalOrder())
                .orElse(clock.today());
        return study.sessions(userId, from, to).stream().collect(Collectors.toMap(SessionDto::id, Function.identity()));
    }

    /** Blocking calendar items in the time, except the block's own session. */
    List<String> conflicts(UUID userId, Instant start, Instant end, UUID ownSession) {
        LocalDate from = clock.toLocalDate(start);
        LocalDate to = clock.toLocalDate(end);
        return calendar.events(userId, from, to, false).stream().filter(CalendarItem::blocking)
                .filter(c -> c.start().isBefore(end) && start.isBefore(c.end()))
                .filter(c -> ownSession == null || !(c.sourceType() == SourceType.STUDY_SESSION
                        && ownSession.equals(c.sourceId())))
                .map(CalendarItem::title).toList();
    }

    // ------------------------------------------------------------------ inputs of the scheduler

    private record Context(List<StudyItem> items, List<StudyItem> planningItems, List<Slot> free, List<Slot> riskFree,
                           Map<LocalDate, Integer> load) {
    }

    /**
     * Items with the time already planned for them, the free time of the horizon, the study load per day, and the
     * free time until the last deadline for the risk check.
     */
    private Context context(UUID userId, PlannerSettings s, Instant now) {
        LocalDate today = clock.today();
        LocalDate horizonEnd = today.plusDays(s.getHorizonDays() - 1L);
        List<StudyItem> raw = studyItems.open(userId);
        LocalDate lastDeadline = raw.stream().map(i -> clock.toLocalDate(i.deadline())).max(Comparator.naturalOrder())
                .orElse(horizonEnd);
        LocalDate riskEnd = lastDeadline.isAfter(horizonEnd) ? lastDeadline : horizonEnd;
        if (riskEnd.isAfter(today.plusDays(CalendarService.MAX_FREE_DAYS))) {
            riskEnd = today.plusDays(CalendarService.MAX_FREE_DAYS);
        }

        // study already planned: own sessions linked to an assignment, accepted planner blocks
        List<SessionDto> future = study.sessions(userId, today, riskEnd).stream()
                .filter(x -> x.status() == StudySession.Status.PLANNED && x.plannedStart().isAfter(now)).toList();
        Map<UUID, UUID> sessionItem = new HashMap<>();
        blocks.findByUserIdAndStatus(userId, PlanBlock.Status.ACCEPTED).stream()
                .filter(b -> b.getSessionId() != null).forEach(b -> sessionItem.put(b.getSessionId(), b.getItemId()));
        // revision the student planned without an assignment counts for the module's next exam
        Map<UUID, UUID> nextExam = new HashMap<>();
        raw.stream().filter(i -> i.kind() == StudyItem.Kind.EXAM).sorted(Comparator.comparing(StudyItem::deadline))
                .forEach(i -> nextExam.putIfAbsent(i.moduleId(), i.id()));
        Map<UUID, Integer> covered = new HashMap<>();
        Map<LocalDate, Integer> load = new HashMap<>();
        for (SessionDto x : future) {
            UUID item = sessionItem.getOrDefault(x.id(), x.assignmentId());
            if (item == null && x.module() != null) {
                item = nextExam.get(x.module().id());
            }
            if (item != null) {
                covered.merge(item, x.plannedMinutes(), Integer::sum);
            }
            load.merge(clock.toLocalDate(x.plannedStart()), x.plannedMinutes(), Integer::sum);
        }
        List<StudyItem> items = raw.stream().map(i -> i.withCovered(covered.getOrDefault(i.id(), 0))).toList();

        Duration buffer = Duration.ofMinutes(s.getBreakMinutes());
        Duration minLength = Duration.ofMinutes(Math.min(30, s.getBlockMinutes()));
        List<Slot> riskFree = toSlots(calendar.freeIntervals(userId, today, riskEnd, minLength, buffer));
        Instant horizonStop = clock.startOfDay(horizonEnd.plusDays(1));
        List<Slot> free = riskFree.stream().filter(x -> x.start().isBefore(horizonStop))
                .map(x -> x.end().isAfter(horizonStop) ? new Slot(x.start(), horizonStop) : x).toList();

        // items due after the horizon get their fair share of it, so a far exam does not take the whole week
        double horizonDays = Duration.between(now, horizonStop).toMinutes() / 1440.0;
        List<StudyItem> planning = items.stream().map(i -> {
            if (!i.deadline().isAfter(horizonStop)) {
                return i;
            }
            double daysLeft = Duration.between(now, i.deadline()).toMinutes() / 1440.0;
            int target = (int) Math.ceil(i.remainingMinutes() * Math.min(1, horizonDays / daysLeft));
            int need = Math.max(0, target - i.coveredMinutes());
            return new StudyItem(i.kind(), i.id(), i.moduleId(), i.moduleCode(), i.title(), i.deadline(),
                    i.weight(), need / 60.0, 0, i.difficulty(), 0);
        }).toList();
        return new Context(items, planning, free, riskFree, load);
    }

    private static List<Slot> toSlots(List<Interval> intervals) {
        return intervals.stream().map(i -> new Slot(i.start(), i.end())).toList();
    }

    // ------------------------------------------------------------------ deadline risk (E24-06)

    public record Risk(StudyItem item, DeadlineRisk.Result result, int plannedMinutes) {
    }

    @Transactional(readOnly = true)
    public List<Risk> risks(UUID userId) {
        PlannerSettings s = settingsOf(userId);
        Instant now = clock.now();
        Context ctx = context(userId, s, now);
        return ctx.items.stream().map(i -> new Risk(i,
                DeadlineRisk.of(i, ctx.riskFree, s.getMaxMinutesPerDay(), s.getBlockMinutes(), now),
                i.coveredMinutes())).toList();
    }

    // ------------------------------------------------------------------ review and accept (E24-04)

    @Transactional
    public AcceptResult accept(UUID userId, List<UUID> ids) {
        lock(userId);
        List<PlanBlock> chosen = (ids == null || ids.isEmpty())
                ? blocks.findByUserIdAndStatus(userId, PlanBlock.Status.PROPOSED)
                : blocks.findByUserIdAndIdIn(userId, ids).stream()
                .filter(b -> b.getStatus() == PlanBlock.Status.PROPOSED).toList();
        if (chosen.isEmpty()) {
            throw new BadRequestException("NOTHING_TO_ACCEPT", "There are no proposed study blocks to accept.");
        }
        int ok = 0;
        List<String> problems = new ArrayList<>();
        for (PlanBlock b : chosen.stream().sorted(Comparator.comparing(PlanBlock::getStartAt)).toList()) {
            if (!b.getStartAt().isAfter(clock.now())) {
                problems.add(b.getTitle() + ": the time has passed");
                continue;
            }
            List<String> clash = conflicts(userId, b.getStartAt(), b.getEndAt(), null);
            if (!clash.isEmpty()) {
                problems.add(b.getTitle() + ": clashes with " + clash.getFirst());
                continue;
            }
            acceptOne(userId, b);
            ok++;
        }
        return new AcceptResult(ok, chosen.size() - ok, problems);
    }

    private void acceptOne(UUID userId, PlanBlock b) {
        SessionDto s = study.plan(userId, new StudyService.SessionRequest(b.getModuleId(),
                b.getItemType() == StudyItem.Kind.ASSIGNMENT ? b.getItemId() : null, b.getTitle(), b.getStartAt(),
                b.minutes(), NOTE));
        b.setSessionId(s.id());
        b.setStatus(PlanBlock.Status.ACCEPTED);
    }

    /** Removes a block; an accepted block also loses its study session if it has not been studied. */
    @Transactional
    public void remove(UUID userId, UUID id) {
        remove(userId, block(userId, id));
    }

    /** An assignment or exam is being deleted: nothing stays planned for it, with or without automatic re-planning. */
    @EventListener
    @Transactional
    public void onItemDeleting(StudyItemDeletingEvent event) {
        lock(event.userId());
        blocks.findByUserIdAndItemId(event.userId(), event.itemId()).forEach(b -> remove(event.userId(), b));
    }

    private void remove(UUID userId, PlanBlock b) {
        if (b.getStatus() == PlanBlock.Status.ACCEPTED && b.getSessionId() != null && b.getStartAt().isAfter(clock.now())) {
            try {
                study.deleteSession(userId, b.getSessionId());
            } catch (NotFoundException ignored) {
                // already deleted from the study page
            }
        }
        blocks.delete(b);
    }

    @Transactional
    public BlockDto lock(UUID userId, UUID id, boolean locked) {
        PlanBlock b = block(userId, id);
        if (locked && b.getStatus() != PlanBlock.Status.ACCEPTED) {
            throw new BadRequestException("NOT_ACCEPTED", "Accept the block before locking it.");
        }
        b.setLocked(locked);
        return dto(b, academic.moduleRefs(userId));
    }

    /** Moves a block to a new start; a block the user moved by hand is locked so re-planning keeps it. */
    @Transactional
    public BlockDto move(UUID userId, UUID id, MoveRequest req) {
        PlanBlock b = block(userId, id);
        if (b.getStatus() == PlanBlock.Status.MISSED) {
            throw new BadRequestException("MISSED_BLOCK", "A missed block cannot be moved. Make a new plan instead.");
        }
        Instant start = req.start();
        if (!start.isAfter(clock.now())) {
            throw new BadRequestException("IN_THE_PAST", "Choose a time in the future.");
        }
        Instant end = start.plus(Duration.ofMinutes(b.minutes()));
        requireFree(userId, start, end, b.getSessionId(), b.getId());
        b.setStartAt(start);
        b.setEndAt(end);
        if (b.getStatus() == PlanBlock.Status.ACCEPTED && b.getSessionId() != null) {
            study.update(userId, b.getSessionId(), new StudyService.SessionRequest(b.getModuleId(),
                    b.getItemType() == StudyItem.Kind.ASSIGNMENT ? b.getItemId() : null, b.getTitle(), start,
                    b.minutes(), NOTE));
            b.setLocked(true);
        }
        b.setReason("Moved by you" + (b.isLocked() ? " · locked" : ""));
        return dto(b, academic.moduleRefs(userId));
    }

    /**
     * Adds a study block where the user clicked in the week (E24-04). It is proposed like the planner's own blocks,
     * so the user can accept it at once or later; the time must be free, in the future and before the deadline.
     */
    @Transactional
    public BlockDto add(UUID userId, AddRequest req) {
        lock(userId);
        StudyItem item = studyItems.open(userId).stream()
                .filter(i -> i.kind() == req.kind() && i.id().equals(req.itemId())).findFirst()
                .orElseThrow(() -> new NotFoundException("Open assignment or exam"));
        Instant now = clock.now();
        Instant start = req.start();
        if (!start.isAfter(now)) {
            throw new BadRequestException("IN_THE_PAST", "Choose a time in the future.");
        }
        int minutes = req.minutes() == null ? storedSettings(userId).getBlockMinutes() : req.minutes();
        Instant end = start.plus(Duration.ofMinutes(minutes));
        if (end.isAfter(item.deadline())) {
            throw new BadRequestException("AFTER_DEADLINE", "That time is after the deadline of " + item.title() + ".");
        }
        requireFree(userId, start, end, null, null);
        PlanBlock b = new PlanBlock();
        b.setUserId(userId);
        b.setItemType(item.kind());
        b.setItemId(item.id());
        b.setModuleId(item.moduleId());
        b.setTitle(title(item));
        b.setStartAt(start);
        b.setEndAt(end);
        b.setPriority(BigDecimal.valueOf(StudyPriority.score(item, now)).setScale(1, RoundingMode.HALF_UP));
        b.setReason("Added by you");
        blocks.save(b);
        return dto(b, academic.moduleRefs(userId));
    }

    /** The time must not clash with the calendar or with another proposed block. */
    private void requireFree(UUID userId, Instant start, Instant end, UUID ownSession, UUID ownBlock) {
        List<String> clash = new ArrayList<>(conflicts(userId, start, end, ownSession));
        for (PlanBlock other : blocks.findByUserIdAndStatus(userId, PlanBlock.Status.PROPOSED)) {
            if (!other.getId().equals(ownBlock) && other.getStartAt().isBefore(end) && start.isBefore(other.getEndAt())) {
                clash.add(other.getTitle());
            }
        }
        if (!clash.isEmpty()) {
            throw new BadRequestException("SLOT_TAKEN", "That time clashes with " + clash.getFirst() + ".");
        }
    }

    /**
     * One plan change per user at a time: an event-driven re-plan waits for a manual one and then sees its result.
     * The user's row is then held with a key-share lock before any block is touched, so a background re-plan and an
     * account deletion run one after the other instead of deadlocking on study_plan_blocks: if the account is being
     * deleted the re-plan waits for it and then stops, and a deletion waits for a running re-plan to finish.
     */
    private void lock(UUID userId) {
        jdbc.query("select pg_advisory_xact_lock(hashtext(?))", rs -> null, "planner:" + userId);
        if (jdbc.queryForList("select 1 from users where id = ? for key share", userId).isEmpty()) {
            throw new NotFoundException("Account");
        }
    }

    private PlanBlock block(UUID userId, UUID id) {
        return blocks.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Study block"));
    }

    /** Users whose plan is re-checked automatically. */
    @Transactional(readOnly = true)
    public List<UUID> autoReplanUsers() {
        return settingsRepo.findByAutoReplanTrue().stream().map(PlannerSettings::getUserId).toList();
    }

    /** Re-planning only matters for users who use the planner. */
    @Transactional(readOnly = true)
    public boolean usesPlanner(UUID userId) {
        return settingsRepo.findById(userId).map(PlannerSettings::isAutoReplan).orElse(false)
                && (blocks.existsByUserIdAndStatus(userId, PlanBlock.Status.ACCEPTED)
                || blocks.existsByUserIdAndStatus(userId, PlanBlock.Status.PROPOSED));
    }

    private static BlockDto dto(PlanBlock b, Map<UUID, ModuleRef> mods) {
        ModuleRef m = mods.get(b.getModuleId());
        return new BlockDto(b.getId(), b.getItemType(), b.getItemId(), b.getModuleId(), m == null ? null : m.code(),
                m == null ? null : m.color(), b.getTitle(), b.getStartAt(), b.getEndAt(), b.minutes(), b.getStatus(),
                b.isLocked(), b.getSessionId(), b.getPriority().doubleValue(), b.getPenalty().doubleValue(),
                b.getReason());
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
