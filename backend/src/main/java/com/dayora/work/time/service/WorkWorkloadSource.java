package com.dayora.work.time.service;

import com.dayora.common.spi.WorkloadSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Shifts, meetings and logged work time for the workload view (E16-05). */
@Component
public class WorkWorkloadSource implements WorkloadSource {

    private final ScheduleService schedule;

    public WorkWorkloadSource(ScheduleService schedule) {
        this.schedule = schedule;
    }

    @Override
    public Category category() {
        return Category.WORK;
    }

    @Override
    public long minutes(UUID userId, LocalDate from, LocalDate to) {
        return schedule.workMinutes(userId, from, to);
    }
}
