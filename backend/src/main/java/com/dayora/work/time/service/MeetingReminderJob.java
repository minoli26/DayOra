package com.dayora.work.time.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks every minute for meetings whose reminder time has come (E16-01). */
@Component
public class MeetingReminderJob {

    private static final Logger log = LoggerFactory.getLogger(MeetingReminderJob.class);

    private final ScheduleService schedule;

    public MeetingReminderJob(ScheduleService schedule) {
        this.schedule = schedule;
    }

    @Scheduled(cron = "${dayora.jobs.meeting-reminders-cron:0 * * * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void run() {
        int sent = schedule.sendDueReminders();
        if (sent > 0) {
            log.info("Meeting reminder job sent {} reminder(s)", sent);
        }
    }
}
