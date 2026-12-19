package com.dayora.calendar.service;

import com.dayora.auth.UserDirectory;
import com.dayora.calendar.domain.CalendarConflictAlert;
import com.dayora.calendar.domain.CalendarPreference;
import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.calendar.event.CalendarConflictDetectedEvent;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.MoveScope;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.repository.CalendarConflictAlertRepository;
import com.dayora.calendar.repository.CalendarPreferenceRepository;
import com.dayora.calendar.service.ConflictDetector.Clash;
import com.dayora.calendar.service.FreeSlotFinder.Interval;
import com.dayora.calendar.service.FreeSlotFinder.WakingHours;
import com.dayora.calendar.spi.CalendarSource;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The unified calendar (E18): merges every module's items, moves them, finds free time and spots conflicts.
 */
@Service
public class CalendarService {

    private static final Logger log = LoggerFactory.getLogger(CalendarService.class);

    public static final int MAX_RANGE_DAYS = 92;
    /** One day is added on each side, and sources accept at most {@link #MAX_RANGE_DAYS}. */
    public static final int MAX_FREE_DAYS = 62;
    public static final int DEFAULT_BUFFER_MINUTES = 10;
    static final int ALTERNATIVE_DAYS = 3;
    static final int ALTERNATIVE_COUNT = 3;
    static final int GRID_MINUTES = 15;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final Map<SourceType, CalendarSource> sources = new EnumMap<>(SourceType.class);
    private final CalendarPreferenceRepository preferences;
    private final CalendarConflictAlertRepository alerts;
    private final UserDirectory users;
    private final NotificationService notifications;
    private final ApplicationEventPublisher publisher;
    private final AppClock clock;
    private final TransactionTemplate tx;

    public CalendarService(List<CalendarSource> sourceBeans, CalendarPreferenceRepository preferences,
                           CalendarConflictAlertRepository alerts, UserDirectory users,
                           NotificationService notifications, ApplicationEventPublisher publisher, AppClock clock,
                           PlatformTransactionManager txManager) {
        for (CalendarSource s : sourceBeans) {
            s.types().forEach(t -> sources.put(t, s));
        }
        this.preferences = preferences;
        this.alerts = alerts;
        this.users = users;
        this.notifications = notifications;
        this.publisher = publisher;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    // ------------------------------------------------------------------ DTOs

    public record MoveRequest(@NotBlank String eventId, @NotNull Instant originalStart, @NotNull Instant start,
                              @NotNull Instant end, MoveScope scope, Boolean confirmFixed) {
    }

    public record MoveResult(CalendarItem item, List<CalendarItem> conflicts) {
    }

    public record CheckRequest(@NotNull Instant start, @NotNull Instant end, String ignoreId) {
    }

    public record CheckResult(boolean conflict, List<CalendarItem> conflicts, List<Interval> alternatives) {
    }

    public record ClashDto(CalendarItem first, CalendarItem second, long overlapMinutes) {
    }

    public record FreeSlotDto(Instant start, Instant end, long minutes) {
    }

    public record PreferencesDto(List<SourceType> hiddenTypes, List<UUID> hiddenModules, String defaultView) {
    }

    public record PreferencesRequest(List<SourceType> hiddenTypes, @Size(max = 100) List<UUID> hiddenModules,
                                     @Size(max = 30) String defaultView) {
    }

    // ------------------------------------------------------------------ reading

    /** Every item between the two dates, optionally narrowed by the saved filters (E18-02/E18-03). */
    public List<CalendarItem> events(UUID userId, LocalDate from, LocalDate to, boolean applyFilters) {
        checkRange(from, to);
        List<CalendarItem> all = collect(userId, from, to);
        if (!applyFilters) {
            return all;
        }
        PreferencesDto prefs = preferences(userId);
        Set<SourceType> hiddenTypes = Set.copyOf(prefs.hiddenTypes());
        Set<UUID> hiddenModules = Set.copyOf(prefs.hiddenModules());
        return all.stream()
                .filter(i -> !hiddenTypes.contains(i.sourceType()))
                .filter(i -> i.moduleId() == null || !hiddenModules.contains(i.moduleId()))
                .toList();
    }

    /**
     * Items from every source; a failing source is logged and skipped so one bug can't blank the calendar. Callers
     * must not hold a transaction: the failing service would mark it rollback-only and fail the whole request.
     */
    List<CalendarItem> collect(UUID userId, LocalDate from, LocalDate to) {
        List<CalendarItem> out = new ArrayList<>();
        for (CalendarSource s : Set.copyOf(sources.values())) {
            try {
                out.addAll(s.items(userId, from, to));
            } catch (RuntimeException ex) {
                log.warn("Calendar source {} failed for user {}: {}", s.types(), userId, ex.toString());
            }
        }
        out.sort(Comparator.comparing(CalendarItem::start).thenComparing(CalendarItem::id));
        return out;
    }

    /**
     * Every occurrence of one item in the range, whatever its filters. Unlike {@link #events} this asks only the
     * owning source and lets its failure through, so callers can tell "gone" from "could not be read".
     */
    public List<CalendarItem> occurrences(UUID userId, String itemId, LocalDate from, LocalDate to) {
        checkRange(from, to);
        ParsedId id = ParsedId.parse(itemId);
        return sources.get(id.type()).items(userId, from, to).stream()
                .filter(i -> i.sourceType() == id.type() && i.sourceId().equals(id.sourceId()))
                .sorted(Comparator.comparing(CalendarItem::start)).toList();
    }

    // ------------------------------------------------------------------ moving (E18-04)

    public MoveResult move(UUID userId, MoveRequest req) {
        if (req.end().isBefore(req.start())) {
            throw new BadRequestException("END_BEFORE_START", "The item must end after it starts.");
        }
        ParsedId id = ParsedId.parse(req.eventId());
        CalendarSource source = sources.get(id.type());
        if (source == null) {
            throw new NotFoundException("Calendar source");
        }
        LocalDate day = id.occurrence() != null ? id.occurrence() : clock.toLocalDate(req.originalStart());
        CalendarItem item = source.items(userId, day.minusDays(1), day.plusDays(1)).stream()
                .filter(i -> i.id().equals(req.eventId())).findFirst()
                .orElseThrow(() -> new NotFoundException("Calendar item"));
        if (!item.movable()) {
            throw new BadRequestException("NOT_MOVABLE", "\"" + item.title() + "\" can't be moved from the calendar.");
        }
        if (item.fixed() && !Boolean.TRUE.equals(req.confirmFixed())) {
            throw new ConflictException("FIXED_ITEM", "\"" + item.title()
                    + "\" is a fixed commitment. Confirm to move it anyway.");
        }
        MoveScope scope = req.scope() == null ? MoveScope.THIS : req.scope();
        LocalDate occurrence = id.occurrence() != null ? id.occurrence() : clock.toLocalDate(item.start());
        tx.executeWithoutResult(t -> {
            source.move(userId, id.sourceId(), occurrence, req.start(), req.end(), scope);
            publisher.publishEvent(new CalendarChangedEvent(userId));
        });

        LocalDate newDay = clock.toLocalDate(req.start());
        List<CalendarItem> around = collect(userId, newDay.minusDays(1), newDay.plusDays(1));
        CalendarItem moved = around.stream()
                .filter(i -> i.sourceType() == id.type() && i.sourceId().equals(id.sourceId())
                        && !i.start().isAfter(req.start()) && !i.end().isBefore(req.start()))
                .findFirst().orElse(item);
        List<CalendarItem> conflicts = item.blocking()
                ? ConflictDetector.overlapping(around, req.start(), req.end(), moved.id()).stream()
                .filter(i -> !(i.sourceType() == id.type() && i.sourceId().equals(id.sourceId()))).toList()
                : List.of();
        return new MoveResult(moved, conflicts);
    }

    // ------------------------------------------------------------------ conflicts (E18-06)

    /** What a block of time would clash with, plus up to three nearby free slots of the same length. */
    public CheckResult check(UUID userId, CheckRequest req) {
        if (!req.end().isAfter(req.start())) {
            throw new BadRequestException("END_BEFORE_START", "The block must end after it starts.");
        }
        LocalDate day = clock.toLocalDate(req.start());
        List<CalendarItem> around = collect(userId, day.minusDays(1), clock.toLocalDate(req.end()).plusDays(1));
        List<CalendarItem> conflicts = ConflictDetector.overlapping(around, req.start(), req.end(), req.ignoreId());
        List<Interval> alternatives = conflicts.isEmpty() ? List.of()
                : alternatives(userId, req.start(), req.end(), req.ignoreId());
        return new CheckResult(!conflicts.isEmpty(), conflicts, alternatives);
    }

    /** Free slots of the same length within ±3 days, closest to the wanted time first (15-minute grid). */
    public List<Interval> alternatives(UUID userId, Instant start, Instant end, String ignoreId) {
        Duration length = Duration.between(start, end);
        LocalDate day = clock.toLocalDate(start);
        LocalDate from = day.minusDays(ALTERNATIVE_DAYS);
        LocalDate to = day.plusDays(ALTERNATIVE_DAYS);
        List<Interval> busy = collect(userId, from.minusDays(1), to.plusDays(1)).stream()
                .filter(CalendarItem::blocking)
                .filter(i -> ignoreId == null || !ConflictDetector.sameItem(i.id(), ignoreId))
                .map(i -> new Interval(i.start(), i.end())).toList();
        List<Interval> free = FreeSlotFinder.find(busy, from, to, wakingHours(userId), clock.zone(),
                Duration.ofMinutes(DEFAULT_BUFFER_MINUTES), length, clock.now());
        return FreeSlotFinder.nearest(free, start, length, ALTERNATIVE_COUNT, GRID_MINUTES);
    }

    /** Every clash between blocking items in the range. */
    public List<ClashDto> conflicts(UUID userId, LocalDate from, LocalDate to) {
        checkRange(from, to);
        return ConflictDetector.clashes(collect(userId, from, to)).stream()
                .map(c -> new ClashDto(c.first(), c.second(), c.overlapMinutes())).toList();
    }

    /**
     * Notifies the user about clashes in the next {@code days} days that were not reported before (nightly job and
     * after every move). Returns how many new clashes were found.
     */
    public int reportNewConflicts(UUID userId, int days) {
        LocalDate today = clock.today();
        int found = 0;
        for (Clash c : ConflictDetector.clashes(collect(userId, today, today.plusDays(days)))) {
            if (c.second().start().isBefore(clock.now())) {
                continue;
            }
            String key = pairKey(c.first(), c.second());
            if (alerts.existsByUserIdAndPairKey(userId, key)) {
                continue;
            }
            tx.executeWithoutResult(t -> {
                CalendarConflictAlert a = new CalendarConflictAlert();
                a.setUserId(userId);
                a.setPairKey(key);
                alerts.save(a);
                notifications.notify(userId, "CALENDAR_CONFLICT", Notification.Severity.WARNING,
                        "Schedule clash on " + WHEN.withZone(clock.zone()).format(c.second().start()),
                        "\"" + c.first().title() + "\" overlaps \"" + c.second().title() + "\" by "
                                + c.overlapMinutes() + " min.",
                        "/calendar?date=" + clock.toLocalDate(c.second().start()));
                publisher.publishEvent(new CalendarConflictDetectedEvent(userId, c.first(), c.second(),
                        c.overlapMinutes()));
            });
            found++;
        }
        return found;
    }

    static String pairKey(CalendarItem a, CalendarItem b) {
        String x = a.id() + "|" + a.start().getEpochSecond();
        String y = b.id() + "|" + b.start().getEpochSecond();
        String key = x.compareTo(y) < 0 ? x + "~" + y : y + "~" + x;
        return key.length() <= 200 ? key : Integer.toHexString(key.hashCode()) + key.substring(key.length() - 190);
    }

    // ------------------------------------------------------------------ free time (E18-05)

    public List<FreeSlotDto> freeSlots(UUID userId, LocalDate from, LocalDate to, int minMinutes, int bufferMinutes) {
        checkRange(from, to);
        if (minMinutes < 5 || minMinutes > 720) {
            throw new BadRequestException("BAD_LENGTH", "Minimum length must be 5 to 720 minutes.");
        }
        if (bufferMinutes < 0 || bufferMinutes > 120) {
            throw new BadRequestException("BAD_BUFFER", "Buffer must be 0 to 120 minutes.");
        }
        return freeIntervals(userId, from, to, Duration.ofMinutes(minMinutes), Duration.ofMinutes(bufferMinutes))
                .stream().map(i -> new FreeSlotDto(i.start(), i.end(), i.minutes())).toList();
    }

    /** Free time used by other features (the study scheduler, insights) without going through HTTP. */
    public List<Interval> freeIntervals(UUID userId, LocalDate from, LocalDate to, Duration minLength,
                                       Duration buffer) {
        checkRange(from, to);
        if (ChronoUnit.DAYS.between(from, to) > MAX_FREE_DAYS) {
            throw new BadRequestException("RANGE_TOO_LARGE", "Search at most " + MAX_FREE_DAYS + " days for free time.");
        }
        List<Interval> busy = collect(userId, from.minusDays(1), to.plusDays(1)).stream()
                .filter(CalendarItem::blocking).map(i -> new Interval(i.start(), i.end())).toList();
        return FreeSlotFinder.find(busy, from, to, wakingHours(userId), clock.zone(), buffer, minLength, clock.now());
    }

    WakingHours wakingHours(UUID userId) {
        return users.profile(userId)
                .map(p -> WakingHours.fromSleepWindow(p.getSleepStart(), p.getSleepEnd()))
                .orElse(WakingHours.DEFAULT);
    }

    // ------------------------------------------------------------------ preferences (E18-03)

    @Transactional(readOnly = true)
    public PreferencesDto preferences(UUID userId) {
        return preferences.findByUserId(userId).map(CalendarService::dto)
                .orElse(new PreferencesDto(List.of(), List.of(), "timeGridWeek"));
    }

    @Transactional
    public PreferencesDto savePreferences(UUID userId, PreferencesRequest req) {
        CalendarPreference p = preferences.findByUserId(userId).orElseGet(() -> {
            CalendarPreference n = new CalendarPreference();
            n.setUserId(userId);
            return n;
        });
        if (req.hiddenTypes() != null) {
            p.setHiddenTypes(req.hiddenTypes().stream().distinct().map(Enum::name).collect(Collectors.joining(",")));
        }
        if (req.hiddenModules() != null) {
            p.setHiddenModules(req.hiddenModules().stream().distinct().map(UUID::toString)
                    .collect(Collectors.joining(",")));
        }
        if (req.defaultView() != null) {
            if (!Set.of("timeGridDay", "timeGridWeek", "dayGridMonth", "listWeek").contains(req.defaultView())) {
                throw new BadRequestException("BAD_VIEW", "View must be day, week, month or list.");
            }
            p.setDefaultView(req.defaultView());
        }
        return dto(preferences.save(p));
    }

    private static PreferencesDto dto(CalendarPreference p) {
        List<SourceType> types = Arrays.stream(p.getHiddenTypes().split(",")).filter(s -> !s.isBlank())
                .map(s -> {
                    try {
                        return SourceType.valueOf(s);
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                }).filter(java.util.Objects::nonNull).toList();
        List<UUID> modules = Arrays.stream(p.getHiddenModules().split(",")).filter(s -> !s.isBlank())
                .map(UUID::fromString).toList();
        return new PreferencesDto(types, modules, p.getDefaultView());
    }

    // ------------------------------------------------------------------ helpers

    static void checkRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BadRequestException("INVALID_RANGE", "'to' must be on or after 'from'.");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new BadRequestException("RANGE_TOO_LARGE", "Choose a range of at most " + MAX_RANGE_DAYS + " days.");
        }
    }

    /** {@code TYPE:uuid} or {@code TYPE:uuid@yyyy-MM-dd}. */
    record ParsedId(SourceType type, UUID sourceId, LocalDate occurrence) {

        static ParsedId parse(String id) {
            try {
                int colon = id.indexOf(':');
                int at = id.indexOf('@');
                SourceType type = SourceType.valueOf(id.substring(0, colon));
                UUID sourceId = UUID.fromString(at < 0 ? id.substring(colon + 1) : id.substring(colon + 1, at));
                LocalDate occurrence = at < 0 ? null : LocalDate.parse(id.substring(at + 1));
                return new ParsedId(type, sourceId, occurrence);
            } catch (RuntimeException ex) {
                throw new BadRequestException("BAD_EVENT_ID", "Unknown calendar item id.");
            }
        }
    }
}
