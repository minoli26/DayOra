package com.dayora.personal.service;

import com.dayora.common.spi.WorkloadSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Routine time plus estimated to-dos, for the combined workload view (E16-05). */
@Component
public class PersonalWorkloadSource implements WorkloadSource {

    private final RoutineService routines;
    private final PersonalTaskService tasks;

    public PersonalWorkloadSource(RoutineService routines, PersonalTaskService tasks) {
        this.routines = routines;
        this.tasks = tasks;
    }

    @Override
    public Category category() {
        return Category.PERSONAL;
    }

    @Override
    public long minutes(UUID userId, LocalDate from, LocalDate to) {
        return routines.plannedMinutes(userId, from, to) + tasks.estimatedMinutes(userId, from, to);
    }
}
