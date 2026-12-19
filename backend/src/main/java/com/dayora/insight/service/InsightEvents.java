package com.dayora.insight.service;

import com.dayora.calendar.event.CalendarChangedEvent;
import com.dayora.common.event.EntityChangedEvent;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import com.dayora.insight.rule.Trigger;
import com.dayora.notification.live.LiveUpdates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns committed domain events into rule evaluations in the background (E21-03). Many changes at once, such as an
 * import, are merged: while an evaluation is waiting, further events for the same user and trigger are dropped.
 */
@Component
public class InsightEvents {

    private static final Logger log = LoggerFactory.getLogger(InsightEvents.class);

    private record Pending(UUID userId, Trigger trigger) {
    }

    private final RuleEngine engine;
    private final LiveUpdates live;
    private final TaskExecutor executor;
    private final Set<Pending> waiting = ConcurrentHashMap.newKeySet();

    public InsightEvents(RuleEngine engine, LiveUpdates live,
                         @Qualifier("applicationTaskExecutor") TaskExecutor executor) {
        this.engine = engine;
        this.live = live;
        this.executor = executor;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onTransaction(TransactionChangedEvent e) {
        submit(e.userId(), Trigger.TRANSACTION);
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onCalendar(CalendarChangedEvent e) {
        submit(e.userId(), Trigger.CALENDAR);
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onEntity(EntityChangedEvent e) {
        switch (e.entity()) {
            case "WorkTask", "PersonalTask", "Assignment", "Exam" -> {
                submit(e.userId(), Trigger.TASK);
                live.publish(e.userId(), "CALENDAR", null);
            }
            case "BillInstance", "RecurringItem", "BillReservation" -> submit(e.userId(), Trigger.BILL);
            case "Budget" -> submit(e.userId(), Trigger.BUDGET);
            case "SavingsGoal", "GoalContribution" -> submit(e.userId(), Trigger.SAVINGS);
            default -> {
                // nothing in the engine depends on it
            }
        }
    }

    public void submit(UUID userId, Trigger trigger) {
        Pending p = new Pending(userId, trigger);
        if (!waiting.add(p)) {
            return;
        }
        try {
            executor.execute(() -> {
                waiting.remove(p); // first, so a change during the evaluation is not missed
                try {
                    engine.evaluate(userId, trigger);
                } catch (RuntimeException ex) {
                    log.warn("Evaluation after {} failed for user {}: {}", trigger, userId, ex.toString());
                }
            });
        } catch (TaskRejectedException ex) {
            waiting.remove(p);
            log.warn("Evaluation after {} was not started, the daily job will catch up: {}", trigger, ex.getMessage());
        }
    }
}
