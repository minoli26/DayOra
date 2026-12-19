package com.dayora.insight.service;

import com.dayora.auth.UserDirectory;
import com.dayora.insight.rule.Trigger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Re-checks time-based rules every morning, because deadlines come closer even when nothing changes. */
@Component
public class InsightJobs {

    private static final Logger log = LoggerFactory.getLogger(InsightJobs.class);

    private final UserDirectory users;
    private final RuleEngine engine;

    public InsightJobs(UserDirectory users, RuleEngine engine) {
        this.users = users;
        this.engine = engine;
    }

    @Scheduled(cron = "${dayora.jobs.daily-insights:0 0 6 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void daily() {
        int created = 0;
        for (UUID userId : users.allUserIds()) {
            try {
                created += engine.evaluate(userId, Trigger.DAILY);
            } catch (RuntimeException ex) {
                log.warn("Daily insights failed for user {}: {}", userId, ex.toString());
            }
        }
        log.info("Daily insights: {} new", created);
    }
}
