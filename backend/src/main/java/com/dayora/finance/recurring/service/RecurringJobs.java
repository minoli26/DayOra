package com.dayora.finance.recurring.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Background jobs (Spring Scheduler): bill generation (E04-02) and due-date reminders (E04-03). */
@Component
public class RecurringJobs {

    private static final Logger log = LoggerFactory.getLogger(RecurringJobs.class);

    private final RecurringService recurring;

    public RecurringJobs(RecurringService recurring) {
        this.recurring = recurring;
    }

    @Scheduled(cron = "${dayora.jobs.generate-bills-cron:0 30 0 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void generateBills() {
        int created = recurring.generateAll();
        log.info("Bill generation job created {} bill instance(s)", created);
    }

    @Scheduled(cron = "${dayora.jobs.bill-reminders-cron:0 0 8 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void sendReminders() {
        int sent = recurring.sendDueReminders();
        log.info("Bill reminder job sent {} reminder(s)", sent);
    }

    /** Catch up after a restart so the horizon is always filled. */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            recurring.generateAll();
        } catch (RuntimeException e) {
            log.warn("Initial bill generation failed: {}", e.getMessage());
        }
    }
}
