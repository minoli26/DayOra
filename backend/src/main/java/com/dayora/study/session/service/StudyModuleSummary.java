package com.dayora.study.session.service;

import com.dayora.study.academic.service.ModuleSummaryContributor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** "Studied this week" and total hours on the module page (E09-04). */
@Component
public class StudyModuleSummary implements ModuleSummaryContributor {

    private final StudyService study;

    public StudyModuleSummary(StudyService study) {
        this.study = study;
    }

    @Override
    public List<Item> summarize(UUID userId, UUID moduleId) {
        return List.of(new Item("study-week", "Studied this week", hours(study.minutesThisWeek(userId, moduleId)),
                        "neutral", 30),
                new Item("study-total", "Total study time", hours(study.totalMinutes(userId, moduleId)), "neutral", 40));
    }

    static String hours(long minutes) {
        return minutes < 60 ? minutes + " min" : String.format(java.util.Locale.ROOT, "%.1f h", minutes / 60.0);
    }
}
