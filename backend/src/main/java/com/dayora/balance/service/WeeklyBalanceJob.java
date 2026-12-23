package com.dayora.balance.service;

import com.dayora.auth.UserDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Every Monday, stores last week's Life Balance Score for every user (E26-03). */
@Component
class WeeklyBalanceJob {

    private static final Logger log = LoggerFactory.getLogger(WeeklyBalanceJob.class);

    private final LifeBalanceService service;
    private final UserDirectory users;

    WeeklyBalanceJob(LifeBalanceService service, UserDirectory users) {
        this.service = service;
        this.users = users;
    }

    @Scheduled(cron = "${dayora.jobs.life-balance:0 30 2 * * MON}", zone = "${dayora.timezone:Asia/Colombo}")
    void run() {
        int done = 0;
        for (UUID id : users.allUserIds()) {
            try {
                service.storeWeek(id, service.thisMonday().minusWeeks(1));
                done++;
            } catch (RuntimeException e) {
                log.warn("Life balance for {} failed: {}", id, e.getMessage());
            }
        }
        log.info("Life Balance Score stored for {} users", done);
    }
}
