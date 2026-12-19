package com.dayora.notification.delivery;

import com.dayora.auth.UserDirectory;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.service.CalendarService;
import com.dayora.common.time.AppClock;
import com.dayora.notification.prefs.NotificationPreference;
import com.dayora.notification.prefs.NotificationPreferenceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The optional morning email: today's plan plus bills and deadlines of the next 7 days (E19-04). */
@Service
public class DailySummaryService {

    private static final Logger log = LoggerFactory.getLogger(DailySummaryService.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final Set<SourceType> UPCOMING =
            Set.of(SourceType.BILL, SourceType.ASSIGNMENT, SourceType.EXAM, SourceType.WORK_TASK);

    private final NotificationPreferenceRepository preferences;
    private final CalendarService calendar;
    private final UserDirectory users;
    private final NotificationMailer mailer;
    private final AppClock clock;

    public DailySummaryService(NotificationPreferenceRepository preferences, CalendarService calendar,
                               UserDirectory users, NotificationMailer mailer, AppClock clock) {
        this.preferences = preferences;
        this.calendar = calendar;
        this.users = users;
        this.mailer = mailer;
        this.clock = clock;
    }

    /** Sends every summary whose time has come today. A refused email is tried again on the next run. */
    public int sendDue() {
        LocalDate today = clock.today();
        int sent = 0;
        for (NotificationPreference p : preferences.findByDailySummaryTrue()) {
            if (today.equals(p.getLastSummaryOn()) || clock.zonedNow().toLocalTime().isBefore(p.getSummaryTime())) {
                continue;
            }
            try {
                var user = users.summaries(List.of(p.getUserId())).get(p.getUserId());
                List<CalendarItem> items = calendar.events(p.getUserId(), today, today.plusDays(7), false);
                if (mailer.send(user.email(), "Your day: " + DAY.format(today), text(user.name(), items, today,
                        clock.zone()), "/")) {
                    p.setLastSummaryOn(today);
                    preferences.save(p);
                    sent++;
                }
            } catch (RuntimeException e) {
                log.warn("Daily summary for user {} failed: {}", p.getUserId(), e.toString());
            }
        }
        return sent;
    }

    static String text(String name, List<CalendarItem> items, LocalDate today, ZoneId zone) {
        StringBuilder sb = new StringBuilder("Good morning ").append(name).append(",\n\nTODAY\n");
        List<CalendarItem> now = items.stream().filter(i -> day(i, zone).equals(today)).toList();
        now.forEach(i -> sb.append("- ").append(i.allDay() ? "All day" : TIME.format(i.start().atZone(zone)))
                .append("  ").append(i.title()).append('\n'));
        if (now.isEmpty()) {
            sb.append("Nothing planned.\n");
        }
        sb.append("\nCOMING UP (7 DAYS)\n");
        List<CalendarItem> next = items.stream().filter(i -> day(i, zone).isAfter(today))
                .filter(i -> UPCOMING.contains(i.sourceType())).toList();
        next.forEach(i -> sb.append("- ").append(DAY.format(i.start().atZone(zone))).append("  ")
                .append(i.title()).append('\n'));
        if (next.isEmpty()) {
            sb.append("No bills or deadlines.\n");
        }
        return sb.toString();
    }

    private static LocalDate day(CalendarItem i, ZoneId zone) {
        return i.start().atZone(zone).toLocalDate();
    }
}
