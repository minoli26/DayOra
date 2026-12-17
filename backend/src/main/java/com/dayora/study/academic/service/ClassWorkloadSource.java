package com.dayora.study.academic.service;

import com.dayora.common.spi.WorkloadSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Lecture, lab and tutorial hours for the workload view (E16-05). */
@Component
public class ClassWorkloadSource implements WorkloadSource {

    private final AcademicService academic;

    public ClassWorkloadSource(AcademicService academic) {
        this.academic = academic;
    }

    @Override
    public Category category() {
        return Category.CLASSES;
    }

    @Override
    public long minutes(UUID userId, LocalDate from, LocalDate to) {
        return academic.classMinutes(userId, from, to);
    }
}
