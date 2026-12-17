package com.dayora.study.session.service;

import com.dayora.common.spi.WorkloadSource;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Logged and planned study time for the workload view (E16-05). */
@Component
public class StudyWorkloadSource implements WorkloadSource {

    private final StudyService study;

    public StudyWorkloadSource(StudyService study) {
        this.study = study;
    }

    @Override
    public Category category() {
        return Category.STUDY;
    }

    @Override
    public long minutes(UUID userId, LocalDate from, LocalDate to) {
        return study.studyMinutes(userId, from, to);
    }
}
