package com.dayora.study.planner.engine;

import java.time.Instant;
import java.util.UUID;

/**
 * Something that needs study time before a deadline: an open assignment or an upcoming exam.
 *
 * @param deadline       study must end by this time (for exams: one hour before it starts)
 * @param weight         share of the module grade in percent, 0 when unknown
 * @param effortHours    total estimated effort; for exams the revision time
 * @param progress       0-100, how much is already done (assignment subtasks, exam topics covered)
 * @param difficulty     1-5
 * @param coveredMinutes study already planned for it in the future (accepted blocks, own study sessions)
 */
public record StudyItem(Kind kind, UUID id, UUID moduleId, String moduleCode, String title, Instant deadline,
                        double weight, double effortHours, int progress, int difficulty, int coveredMinutes) {

    public enum Kind { ASSIGNMENT, EXAM }

    /** Work left in minutes: effort not yet done. */
    public int remainingMinutes() {
        double left = effortHours * 60 * (1 - Math.max(0, Math.min(100, progress)) / 100.0);
        return (int) Math.max(0, Math.round(left));
    }

    /** Minutes the scheduler still has to find: remaining work minus what is already planned. */
    public int unplannedMinutes() {
        return Math.max(0, remainingMinutes() - coveredMinutes);
    }

    public StudyItem withCovered(int minutes) {
        return new StudyItem(kind, id, moduleId, moduleCode, title, deadline, weight, effortHours, progress,
                difficulty, minutes);
    }
}
