package com.dayora.study.progress.service;

import com.dayora.study.academic.service.ModuleSummaryContributor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** "Current average" on the module page (E09-04). */
@Component
public class ProgressModuleSummary implements ModuleSummaryContributor {

    private final ProgressService progress;

    public ProgressModuleSummary(ProgressService progress) {
        this.progress = progress;
    }

    @Override
    public List<Item> summarize(UUID userId, UUID moduleId) {
        return progress.modules(userId).stream().filter(p -> p.module().id().equals(moduleId)).findFirst()
                .map(p -> {
                    if (p.result() != null) {
                        return List.of(new Item("grade", "Final grade", p.result().letter(), "success", 5));
                    }
                    String value = p.currentAverage() == null ? "No marks yet"
                            : p.currentAverage().stripTrailingZeros().toPlainString() + "%"
                            + (p.currentLetter() == null ? "" : " (" + p.currentLetter() + ")");
                    return List.of(new Item("average", "Current average", value, "neutral", 5));
                }).orElse(List.of());
    }
}
