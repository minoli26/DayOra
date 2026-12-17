package com.dayora.common.spi;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Reports how many minutes of a user's week go to one life area. Each epic that owns time (classes, study, work,
 * personal) provides a bean; the workload view (E16-05) adds them up without depending on those epics.
 */
public interface WorkloadSource {

    enum Category { WORK, CLASSES, STUDY, PERSONAL }

    Category category();

    /** Planned or logged minutes between the two dates (both inclusive). */
    long minutes(UUID userId, LocalDate from, LocalDate to);
}
