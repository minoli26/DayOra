package com.dayora.work.time.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import com.dayora.work.task.service.WorkTaskService;
import com.dayora.work.task.service.WorkTaskService.ProjectRef;
import com.dayora.work.time.domain.Meeting;
import com.dayora.work.time.domain.TimeEntry;
import com.dayora.work.time.domain.WorkShift;
import com.dayora.work.time.repository.MeetingRepository;
import com.dayora.work.time.repository.TimeEntryRepository;
import com.dayora.work.time.repository.WorkShiftRepository;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** E16-01 / E16-02: meetings, recurring shifts, the combined work schedule and meeting reminders. */
@Service
public class ScheduleService {

    public static final String DEFAULT_SHIFT_COLOR = "#d97706";
    public static final String MEETING_COLOR = "#6366f1";
    static final Duration MAX_MEETING = Duration.ofHours(12);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final MeetingRepository meetings;
    private final WorkShiftRepository shifts;
    private final TimeEntryRepository entries;
    private final WorkTaskService workTasks;
    private final NotificationService notifications;
    private final AppClock clock;

    public ScheduleService(MeetingRepository meetings, WorkShiftRepository shifts, TimeEntryRepository entries,
                           WorkTaskService workTasks, NotificationService notifications, AppClock clock) {
        this.meetings = meetings;
        this.shifts = shifts;
        this.entries = entries;
        this.workTasks = workTasks;
        this.notifications = notifications;
        this.clock = clock;
    }

    public record MeetingRequest(@NotBlank @Size(max = 150) String title, @NotNull Instant startsAt, @NotNull Instant endsAt,
                                 @Size(max = 150) String location,
                                 @Size(max = 500) @Pattern(regexp = "^https?://\\S+$", message = "must start with http:// or https://") String link,
                                 @Size(max = 5000) String notes, @Min(0) @Max(10080) Integer reminderMinutes, UUID projectId) {
    }

    public record MeetingDto(UUID id, String title, Instant startsAt, Instant endsAt, String location, String link,
                             String notes, Integer reminderMinutes, ProjectRef project) {
    }

    public record ShiftRequest(@NotBlank @Size(max = 100) String title, @NotEmpty List<Integer> days,
                               @NotNull LocalTime startTime, @NotNull LocalTime endTime, @NotNull LocalDate fromDate,
                               LocalDate toDate, @Size(max = 150) String location, boolean fixed,
                               @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String color) {
    }

    public record ShiftDto(UUID id, String title, List<Integer> days, LocalTime startTime, LocalTime endTime,
                           LocalDate fromDate, LocalDate toDate, String location, boolean fixed, String color,
                           long minutesPerWeek) {
    }

    public record ScheduleItem(String kind, UUID id, String title, Instant startsAt, Instant endsAt, String location,
                               String link, String color, boolean fixed) {
    }

    // ---------------------------------------------------------------- meetings

    @Transactional(readOnly = true)
    public List<MeetingDto> listMeetings(UUID userId, LocalDate from, LocalDate to) {
        checkRange(from, to);
        Map<UUID, ProjectRef> ps = projects(userId);
        return meetings.findByUserIdAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(userId,
                clock.startOfDay(to.plusDays(1)), clock.startOfDay(from)).stream().map(m -> dto(m, ps)).toList();
    }

    @Transactional
    public MeetingDto createMeeting(UUID userId, MeetingRequest req) {
        Meeting m = new Meeting();
        m.setUserId(userId);
        apply(userId, m, req);
        return dto(meetings.save(m), projects(userId));
    }

    @Transactional
    public MeetingDto updateMeeting(UUID userId, UUID id, MeetingRequest req) {
        Meeting m = requireMeeting(userId, id);
        apply(userId, m, req);
        return dto(m, projects(userId));
    }

    @Transactional
    public void deleteMeeting(UUID userId, UUID id) {
        meetings.delete(requireMeeting(userId, id));
    }

    private void apply(UUID userId, Meeting m, MeetingRequest req) {
        if (!req.endsAt().isAfter(req.startsAt())) {
            throw new BadRequestException("END_BEFORE_START", "A meeting must end after it starts.");
        }
        if (Duration.between(req.startsAt(), req.endsAt()).compareTo(MAX_MEETING) > 0) {
            throw new BadRequestException("MEETING_TOO_LONG", "A meeting can last at most 12 hours.");
        }
        if (req.projectId() != null && !projects(userId).containsKey(req.projectId())) {
            throw new NotFoundException("Project");
        }
        boolean timingChanged = !req.startsAt().equals(m.getStartsAt()) || !Objects.equals(req.reminderMinutes(), m.getReminderMinutes());
        m.setTitle(req.title().trim());
        m.setStartsAt(req.startsAt());
        m.setEndsAt(req.endsAt());
        m.setLocation(blankToNull(req.location()));
        m.setLink(blankToNull(req.link()));
        m.setNotes(blankToNull(req.notes()));
        m.setReminderMinutes(req.reminderMinutes());
        m.setProjectId(req.projectId());
        if (timingChanged) {
            m.setRemindedAt(null);
        }
    }

    private Meeting requireMeeting(UUID userId, UUID id) {
        return meetings.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Meeting"));
    }

    private MeetingDto dto(Meeting m, Map<UUID, ProjectRef> ps) {
        return new MeetingDto(m.getId(), m.getTitle(), m.getStartsAt(), m.getEndsAt(), m.getLocation(), m.getLink(),
                m.getNotes(), m.getReminderMinutes(), m.getProjectId() == null ? null : ps.get(m.getProjectId()));
    }

    /**
     * Sends one in-app notification per meeting once its reminder time has come (E16-01). Runs every minute;
     * a meeting that already started is skipped.
     */
    @Transactional
    public int sendDueReminders() {
        Instant now = clock.now();
        int sent = 0;
        for (Meeting m : meetings.findReminderCandidates(now, now.plus(Duration.ofDays(7)))) {
            if (m.getStartsAt().minus(Duration.ofMinutes(m.getReminderMinutes())).isAfter(now)) {
                continue;
            }
            String when = HOUR.format(m.getStartsAt().atZone(clock.zone()));
            String message = "Starts at " + when + (m.getLocation() != null ? " in " + m.getLocation() : "")
                    + (m.getLink() != null ? ". Join: " + m.getLink() : ".");
            notifications.notify(m.getUserId(), "MEETING_REMINDER", Notification.Severity.INFO,
                    "Meeting: " + m.getTitle(), message, "/schedule");
            m.setRemindedAt(now);
            sent++;
        }
        return sent;
    }

    // ---------------------------------------------------------------- shifts

    @Transactional(readOnly = true)
    public List<ShiftDto> listShifts(UUID userId) {
        return shifts.findByUserIdOrderByStartTimeAsc(userId).stream().map(ScheduleService::dto).toList();
    }

    @Transactional
    public ShiftDto createShift(UUID userId, ShiftRequest req) {
        WorkShift s = new WorkShift();
        s.setUserId(userId);
        apply(s, req);
        return dto(shifts.save(s));
    }

    @Transactional
    public ShiftDto updateShift(UUID userId, UUID id, ShiftRequest req) {
        WorkShift s = requireShift(userId, id);
        apply(s, req);
        return dto(s);
    }

    @Transactional
    public void deleteShift(UUID userId, UUID id) {
        shifts.delete(requireShift(userId, id));
    }

    private void apply(WorkShift s, ShiftRequest req) {
        if (!req.endTime().isAfter(req.startTime())) {
            throw new BadRequestException("END_BEFORE_START", "A shift must end after it starts (overnight shifts are not supported).");
        }
        if (req.toDate() != null && req.toDate().isBefore(req.fromDate())) {
            throw new BadRequestException("BAD_RANGE", "The end date is before the start date.");
        }
        s.setTitle(req.title().trim());
        s.setDaysMask(ShiftMath.mask(req.days()));
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setFromDate(req.fromDate());
        s.setToDate(req.toDate());
        s.setLocation(blankToNull(req.location()));
        s.setFixed(req.fixed());
        s.setColor(req.color() == null ? DEFAULT_SHIFT_COLOR : req.color().toLowerCase(Locale.ROOT));
    }

    private WorkShift requireShift(UUID userId, UUID id) {
        return shifts.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Shift"));
    }

    private static ShiftDto dto(WorkShift s) {
        return new ShiftDto(s.getId(), s.getTitle(), ShiftMath.days(s.getDaysMask()), s.getStartTime(), s.getEndTime(),
                s.getFromDate(), s.getToDate(), s.getLocation(), s.isFixed(), s.getColor(),
                ShiftMath.minutesPerWeek(s.getDaysMask(), s.getStartTime(), s.getEndTime()));
    }

    // ---------------------------------------------------------------- combined

    /** Meetings and expanded shift occurrences between two dates, in time order. */
    @Transactional(readOnly = true)
    public List<ScheduleItem> schedule(UUID userId, LocalDate from, LocalDate to) {
        checkRange(from, to);
        List<ScheduleItem> items = new ArrayList<>();
        for (MeetingDto m : listMeetings(userId, from, to)) {
            items.add(new ScheduleItem("MEETING", m.id(), m.title(), m.startsAt(), m.endsAt(), m.location(), m.link(),
                    m.project() != null ? m.project().color() : MEETING_COLOR, false));
        }
        for (Window w : shiftWindows(userId, from, to)) {
            WorkShift s = w.shift();
            items.add(new ScheduleItem("SHIFT", s.getId(), s.getTitle(), w.start(), w.end(), s.getLocation(), null,
                    s.getColor(), s.isFixed()));
        }
        items.sort(Comparator.comparing(ScheduleItem::startsAt));
        return items;
    }

    record Window(WorkShift shift, Instant start, Instant end) {
    }

    List<Window> shiftWindows(UUID userId, LocalDate from, LocalDate to) {
        List<Window> out = new ArrayList<>();
        for (WorkShift s : shifts.findByUserIdOrderByStartTimeAsc(userId)) {
            for (LocalDate d : ShiftMath.occurrences(s.getDaysMask(), s.getFromDate(), s.getToDate(), from, to)) {
                out.add(new Window(s, d.atTime(s.getStartTime()).atZone(clock.zone()).toInstant(),
                        d.atTime(s.getEndTime()).atZone(clock.zone()).toInstant()));
            }
        }
        return out;
    }

    /**
     * Work minutes for the workload view (E16-05): shifts + meetings + logged time. Logged time that falls inside a
     * shift is not counted twice.
     */
    @Transactional(readOnly = true)
    public long workMinutes(UUID userId, LocalDate from, LocalDate to) {
        Instant start = clock.startOfDay(from);
        Instant end = clock.startOfDay(to.plusDays(1));
        List<Window> windows = shiftWindows(userId, from, to);
        long total = windows.stream().mapToLong(w -> Duration.between(w.start(), w.end()).toMinutes()).sum();
        total += meetings.findByUserIdAndStartsAtBeforeAndEndsAtAfterOrderByStartsAtAsc(userId, end, start).stream()
                .mapToLong(m -> ShiftMath.overlapMinutes(m.getStartsAt(), m.getEndsAt(), start, end)).sum();
        Instant now = clock.now();
        for (TimeEntry e : entries.findOverlapping(userId, start, end)) {
            Instant s = e.getStartedAt().isBefore(start) ? start : e.getStartedAt();
            Instant f = e.getEndedAt() == null ? (now.isBefore(end) ? now : end) : (e.getEndedAt().isAfter(end) ? end : e.getEndedAt());
            if (!f.isAfter(s)) {
                continue;
            }
            long inShifts = windows.stream().mapToLong(w -> ShiftMath.overlapMinutes(s, f, w.start(), w.end())).sum();
            total += Math.max(0, Duration.between(s, f).toMinutes() - inShifts);
        }
        return total;
    }

    private Map<UUID, ProjectRef> projects(UUID userId) {
        return workTasks.projectRefs(userId).stream().collect(Collectors.toMap(ProjectRef::id, Function.identity()));
    }

    static void checkRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BadRequestException("BAD_RANGE", "'to' is before 'from'.");
        }
        if (from.plusDays(92).isBefore(to)) {
            throw new BadRequestException("RANGE_TOO_LONG", "Ask for at most 3 months at a time.");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
