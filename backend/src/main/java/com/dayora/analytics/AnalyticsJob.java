package com.dayora.analytics;

import com.dayora.auth.UserDirectory;
import com.dayora.insight.rule.Trigger;
import com.dayora.insight.service.InsightEvents;
import com.dayora.insight.service.RuleEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * Runs the anomaly, trend, pattern and subscription analysis at night, one user after another, so it never slows the
 * app down (E23-05). Results are stored as insights. One failing user does not stop the rest.
 */
@Component
public class AnalyticsJob {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsJob.class);

    private final UserDirectory users;
    private final RuleEngine engine;
    private final InsightEvents events;

    public AnalyticsJob(UserDirectory users, RuleEngine engine, InsightEvents events) {
        this.users = users;
        this.engine = engine;
        this.events = events;
    }

    /** Asks for an analysis outside the nightly run, e.g. after demo data was created. */
    public record AnalysisRequested(UUID userId) {
    }

    @Scheduled(cron = "${dayora.jobs.analytics:0 0 2 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void nightly() {
        long start = System.currentTimeMillis();
        int created = 0;
        int failed = 0;
        for (UUID userId : users.allUserIds()) {
            try {
                created += engine.evaluate(userId, Trigger.ANALYTICS);
            } catch (RuntimeException ex) {
                failed++;
                log.warn("Analytics failed for user {}: {}", userId, ex.toString());
            }
        }
        log.info("Nightly analytics: {} new insights, {} users failed, {} ms", created, failed,
                System.currentTimeMillis() - start);
    }

    @TransactionalEventListener
    public void onRequest(AnalysisRequested e) {
        events.submit(e.userId(), Trigger.ANALYTICS);
    }
}
