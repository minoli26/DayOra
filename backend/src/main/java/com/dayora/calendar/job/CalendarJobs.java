package com.dayora.calendar.job;

import com.dayora.auth.UserDirectory;
import com.dayora.calendar.service.CalendarService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Nightly scan of the next two weeks for schedule clashes (E18-06). Each clash is reported once. */
@Component
public class CalendarJobs {

    private static final Logger log = LoggerFactory.getLogger(CalendarJobs.class);

    private final CalendarService calendar;
    private final UserDirectory users;
    private final int days;

    public CalendarJobs(CalendarService calendar, UserDirectory users,
                        @Value("${dayora.calendar.conflict-scan-days:14}") int days) {
        this.calendar = calendar;
        this.users = users;
        this.days = days;
    }

    @Scheduled(cron = "${dayora.jobs.calendar-conflicts-cron:0 0 6 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void scanConflicts() {
        int total = 0;
        for (UUID userId : users.allUserIds()) {
            try {
                total += calendar.reportNewConflicts(userId, days);
            } catch (RuntimeException ex) {
                log.warn("Conflict scan failed for user {}: {}", userId, ex.toString());
            }
        }
        if (total > 0) {
            log.info("Calendar conflict scan found {} new clash(es)", total);
        }
    }
}
