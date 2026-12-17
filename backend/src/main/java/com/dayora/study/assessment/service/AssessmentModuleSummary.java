package com.dayora.study.assessment.service;

import com.dayora.study.academic.service.ModuleSummaryContributor;
import com.dayora.study.assessment.domain.Assignment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Adds "Next deadline" and "Assignments done" to the module detail page (E09-04). */
@Component
public class AssessmentModuleSummary implements ModuleSummaryContributor {

    private final AssessmentService service;

    public AssessmentModuleSummary(AssessmentService service) {
        this.service = service;
    }

    @Override
    public List<Item> summarize(UUID userId, UUID moduleId) {
        List<Item> out = new ArrayList<>();
        var list = service.listAssignments(userId, moduleId, null);
        long done = list.stream().filter(a -> a.status() == Assignment.Status.SUBMITTED
                || a.status() == Assignment.Status.GRADED).count();
        service.deadlines(userId, 365).stream().filter(d -> d.module() != null && moduleId.equals(d.module().id()))
                .findFirst().ifPresentOrElse(d -> out.add(new Item("next-deadline", "Next deadline",
                                d.title() + " - " + d.countdown(), tone(d.urgency()), 10)),
                        () -> out.add(new Item("next-deadline", "Next deadline", "Nothing due", "success", 10)));
        out.add(new Item("assignments", "Assignments done", done + " of " + list.size(), "neutral", 20));
        return out;
    }

    private static String tone(Countdown.Urgency u) {
        return switch (u) {
            case OVERDUE, CRITICAL -> "danger";
            case SOON -> "warning";
            case LATER -> "neutral";
        };
    }
}
