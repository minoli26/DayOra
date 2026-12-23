package com.dayora.study.planner.service;

import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.common.event.EntityChangedEvent;
import com.dayora.common.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Automatic re-planning (E24-05). A change to an assignment, exam, task or the calendar re-plans in the background,
 * after the change is committed; many changes at once (an import, the seed) are merged into one run. Every night
 * the missed-session check runs for all users with automatic re-planning on.
 */
@Component
public class ReplanTriggers {

    private static final Logger log = LoggerFactory.getLogger(ReplanTriggers.class);
    private static final Set<String> ENTITIES = Set.of("Assignment", "Exam", "WorkTask", "PersonalTask");

    private final PlannerService planner;
    private final TaskExecutor executor;
    private final boolean enabled;
    private final Set<UUID> waiting = ConcurrentHashMap.newKeySet();

    public ReplanTriggers(PlannerService planner, @Qualifier("applicationTaskExecutor") TaskExecutor executor,
                          @Value("${dayora.planner.auto-replan:true}") boolean enabled) {
        this.planner = planner;
        this.executor = executor;
        this.enabled = enabled;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onEntity(EntityChangedEvent e) {
        if (ENTITIES.contains(e.entity())) {
            submit(e.userId(), e.entity().equals("Exam") ? "An exam changed"
                    : e.entity().equals("Assignment") ? "An assignment changed" : "Your tasks changed");
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onCalendar(CalendarChangedEvent e) {
        submit(e.userId(), "Your calendar changed");
    }

    void submit(UUID userId, String reason) {
        if (!enabled || userId == null || !waiting.add(userId)) {
            return;
        }
        try {
            executor.execute(() -> {
                waiting.remove(userId);
                run(userId, reason);
            });
        } catch (TaskRejectedException ex) {
            waiting.remove(userId);
            log.warn("Re-plan for {} rejected: {}", userId, ex.getMessage());
        }
    }

    /** Every night: missed blocks are found and their time is planned again. */
    @Scheduled(cron = "${dayora.jobs.study-replan:0 15 5 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void nightly() {
        if (!enabled) {
            return;
        }
        planner.autoReplanUsers().forEach(u -> run(u, "Daily check"));
    }

    private void run(UUID userId, String reason) {
        try {
            if (planner.usesPlanner(userId)) {
                planner.replan(userId, reason);
            }
        } catch (NotFoundException ex) {
            log.debug("Re-plan for {} skipped: the account was deleted", userId);
        } catch (RuntimeException ex) {
            log.warn("Re-plan for {} failed: {}", userId, ex.getMessage());
        }
    }
}
