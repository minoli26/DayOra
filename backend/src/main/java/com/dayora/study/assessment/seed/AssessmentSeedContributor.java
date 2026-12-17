package com.dayora.study.assessment.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.assessment.domain.Assignment;
import com.dayora.study.assessment.domain.Exam;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.assessment.service.AssessmentService.AssignmentRequest;
import com.dayora.study.assessment.service.AssessmentService.ExamRequest;
import com.dayora.study.assessment.service.AssessmentService.GradeRequest;
import com.dayora.study.assessment.service.AssessmentService.SubtaskRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Demo deadlines and exams: graded past coursework, open assignments and an exam week (E00-11 + E10). */
@Component
public class AssessmentSeedContributor implements SeedContributor {

    private final AcademicService academic;
    private final AssessmentService service;

    public AssessmentSeedContributor(AcademicService academic, AssessmentService service) {
        this.academic = academic;
        this.service = service;
    }

    @Override
    public int order() {
        return 30;
    }

    @Override
    public String name() {
        return "deadlines and exams";
    }

    @Override
    public void seed(SeedContext ctx) {
        UUID user = ctx.userId();
        List<ModuleDto> modules = academic.listModules(user, null);
        if (modules.isEmpty()) {
            return;
        }
        LocalDate pastBusy = ctx.busyWeeks().get(1);
        LocalDate nextBusy = ctx.busyWeeks().get(2);
        int i = 0;
        for (ModuleDto m : modules) {
            // Graded coursework from the earlier deadline week.
            var graded = service.createAssignment(user, new AssignmentRequest(m.id(), m.code() + " Coursework 1",
                    "First individual coursework.", at(ctx, pastBusy.plusDays(i % 5), 23, 59), new BigDecimal("20"),
                    new BigDecimal("8"), 3));
            service.changeStatus(user, graded.id(), Assignment.Status.SUBMITTED);
            service.grade(user, graded.id(), new GradeRequest(BigDecimal.valueOf(ctx.between(58, 86, 1)), null,
                    "Good structure. Improve the referencing."));

            // An open assignment due soon, with a checklist.
            var open = service.createAssignment(user, new AssignmentRequest(m.id(), m.code() + " Group project",
                    "Report and presentation.", at(ctx, ctx.today().plusDays(2 + i * 3L), 23, 59), new BigDecimal("30"),
                    new BigDecimal("15"), 2 + i % 4));
            for (String step : List.of("Read the brief", "Research", "Draft the report", "Prepare slides")) {
                open = service.addSubtask(user, open.id(), new SubtaskRequest(step, null));
            }
            if (i % 2 == 0) {
                service.updateSubtask(user, open.subtasks().get(0).id(), new SubtaskRequest("Read the brief", true));
                service.updateSubtask(user, open.subtasks().get(1).id(), new SubtaskRequest("Research", true));
            }

            // Mid-term (past, with result) and final in the coming exam week.
            var mid = service.createExam(user, new ExamRequest(m.id(), m.code() + " Mid-term", Exam.Type.MIDTERM,
                    at(ctx, pastBusy.plusDays(i % 5), 9, 0), 90, "Exam Hall 1", new BigDecimal("20"), null,
                    List.of()));
            service.recordResult(user, mid.id(), new AssessmentService.ExamResultRequest(
                    BigDecimal.valueOf(ctx.between(50, 88, 1)), null));
            service.createExam(user, new ExamRequest(m.id(), m.code() + " Final exam", Exam.Type.FINAL,
                    at(ctx, nextBusy.plusDays(i % 5), i % 2 == 0 ? 9 : 13, 30), 120, "Exam Hall " + (1 + i % 3),
                    new BigDecimal("60"), "Bring student ID.",
                    List.of("Week 1-3 lectures", "Week 4-6 lectures", "Past papers", "Lab exercises")));
            i++;
        }
    }

    private static Instant at(SeedContext ctx, LocalDate day, int hour, int minute) {
        return day.atTime(LocalTime.of(hour, minute)).atZone(ctx.zone()).toInstant();
    }
}
