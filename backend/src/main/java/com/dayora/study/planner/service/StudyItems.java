package com.dayora.study.planner.service;

import com.dayora.common.time.AppClock;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.domain.Exam;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.assessment.service.AssessmentService.AssignmentDto;
import com.dayora.study.assessment.service.AssessmentService.ExamDto;
import com.dayora.study.planner.engine.StudyItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Collects what needs study time (E24-01): open assignments and upcoming exams within {@link #LOOKAHEAD_DAYS}.
 * Effort comes from the assignment's estimate (or 2 + 2 x difficulty hours when there is none); exams need
 * revision time by type, less the share of topics already covered.
 */
@Component
public class StudyItems {

    static final int LOOKAHEAD_DAYS = 42;

    private final AssessmentService assessments;
    private final AppClock clock;

    public StudyItems(AssessmentService assessments, AppClock clock) {
        this.assessments = assessments;
        this.clock = clock;
    }

    public List<StudyItem> open(UUID userId) {
        Instant now = clock.now();
        Instant until = now.plus(Duration.ofDays(LOOKAHEAD_DAYS));
        List<StudyItem> out = new ArrayList<>();
        for (AssignmentDto a : assessments.listAssignments(userId, null, null)) {
            if (a.status() == Assignment.Status.SUBMITTED || a.status() == Assignment.Status.GRADED
                    || a.module() == null || a.dueAt() == null || !a.dueAt().isAfter(now) || a.dueAt().isAfter(until)) {
                continue;
            }
            int difficulty = clampDifficulty(a.difficulty());
            double effort = a.effortHours() != null && a.effortHours().signum() > 0 ? a.effortHours().doubleValue()
                    : 2 + 2.0 * difficulty;
            out.add(new StudyItem(StudyItem.Kind.ASSIGNMENT, a.id(), a.module().id(), a.module().code(), a.title(),
                    a.dueAt(), num(a.weight()), effort, a.progress(), difficulty, 0));
        }
        for (ExamDto e : assessments.listExams(userId, null)) {
            if (e.module() == null || e.startsAt() == null) {
                continue;
            }
            Instant deadline = e.startsAt().minus(Duration.ofHours(1));
            if (!deadline.isAfter(now) || deadline.isAfter(until)) {
                continue;
            }
            out.add(new StudyItem(StudyItem.Kind.EXAM, e.id(), e.module().id(), e.module().code(), e.title(),
                    deadline, num(e.weight()), revisionHours(e.examType()), e.readiness(), examDifficulty(e.examType()),
                    0));
        }
        out.sort(Comparator.comparing(StudyItem::deadline));
        return out;
    }

    /** Revision time an exam needs when nothing is covered yet. */
    static double revisionHours(Exam.Type type) {
        if (type == null) {
            return 6;
        }
        return switch (type) {
            case FINAL -> 12;
            case MIDTERM -> 8;
            case PRACTICAL -> 4;
            case VIVA -> 3;
            case QUIZ -> 2;
        };
    }

    static int examDifficulty(Exam.Type type) {
        return type == Exam.Type.FINAL ? 4 : type == Exam.Type.QUIZ ? 2 : 3;
    }

    private static int clampDifficulty(int d) {
        return d < 1 ? 3 : Math.min(5, d);
    }

    private static double num(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }
}
