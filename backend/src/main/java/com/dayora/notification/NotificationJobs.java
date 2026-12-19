package com.dayora.notification;

import com.dayora.notification.alarm.AlarmService;
import com.dayora.notification.delivery.DailySummaryService;
import com.dayora.notification.reminder.ReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Clock-driven notifications: alarms, reminders and the daily summary email (E19). */
@Component
public class NotificationJobs {

    private static final Logger log = LoggerFactory.getLogger(NotificationJobs.class);
    private static final String ZONE = "${dayora.timezone:Asia/Colombo}";

    private final ReminderService reminders;
    private final AlarmService alarms;
    private final DailySummaryService summaries;

    public NotificationJobs(ReminderService reminders, AlarmService alarms, DailySummaryService summaries) {
        this.reminders = reminders;
        this.alarms = alarms;
        this.summaries = summaries;
    }

    @Scheduled(cron = "${dayora.jobs.alarms-cron:*/5 * * * * *}", zone = ZONE)
    public void alarms() {
        alarms.ringDue();
    }

    @Scheduled(cron = "${dayora.jobs.reminders-cron:10 * * * * *}", zone = ZONE)
    public void reminders() {
        reminders.fireDue();
    }

    @Scheduled(cron = "${dayora.jobs.reminders-resync-cron:40 */5 * * * *}", zone = ZONE)
    public void resyncReminders() {
        reminders.resync();
    }

    @Scheduled(cron = "${dayora.jobs.daily-summary-cron:0 */5 * * * *}", zone = ZONE)
    public void dailySummaries() {
        int sent = summaries.sendDue();
        if (sent > 0) {
            log.info("Sent {} daily summary email(s)", sent);
        }
    }

    @Scheduled(cron = "${dayora.jobs.reminders-cleanup-cron:0 20 3 * * *}", zone = ZONE)
    public void cleanUp() {
        reminders.cleanUp();
    }
}
