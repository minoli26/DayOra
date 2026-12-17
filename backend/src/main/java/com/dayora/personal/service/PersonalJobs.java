package com.dayora.personal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** To-do reminders every minute and today's routine instances shortly after midnight (E17-01, E17-03). */
@Component
public class PersonalJobs {

    private static final Logger log = LoggerFactory.getLogger(PersonalJobs.class);

    private final PersonalTaskService tasks;
    private final RoutineService routines;

    public PersonalJobs(PersonalTaskService tasks, RoutineService routines) {
        this.tasks = tasks;
        this.routines = routines;
    }

    @Scheduled(cron = "${dayora.jobs.todo-reminders-cron:30 * * * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void reminders() {
        int sent = tasks.sendDueReminders();
        if (sent > 0) {
            log.info("To-do reminder job sent {} reminder(s)", sent);
        }
    }

    @Scheduled(cron = "${dayora.jobs.routine-instances-cron:0 5 0 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void routineInstances() {
        log.info("Routine job created {} instance(s) for today", routines.generateToday());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            routines.generateToday();
        } catch (RuntimeException e) {
            log.warn("Initial routine generation failed: {}", e.getMessage());
        }
    }
}
