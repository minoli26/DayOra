package com.dayora.finance.smartentry.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** E08-03: retrains the category models overnight so the day's corrections are picked up. */
@Component
public class SmartEntryJobs {

    private static final Logger log = LoggerFactory.getLogger(SmartEntryJobs.class);

    private final SmartEntryService service;

    public SmartEntryJobs(SmartEntryService service) {
        this.service = service;
    }

    @Scheduled(cron = "${dayora.jobs.smart-entry-retrain:0 15 2 * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void retrain() {
        int n = service.retrainAll();
        log.info("Smart entry: retrained {} category models", n);
    }
}
