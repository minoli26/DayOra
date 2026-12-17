package com.dayora.study.material.service;

import com.dayora.study.academic.service.ModuleSummaryContributor;
import com.dayora.study.material.repository.LectureMaterialRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Number of lecture files on the module page (E09-04). */
@Component
public class MaterialModuleSummary implements ModuleSummaryContributor {

    private final LectureMaterialRepository materials;

    public MaterialModuleSummary(LectureMaterialRepository materials) {
        this.materials = materials;
    }

    @Override
    public List<Item> summarize(UUID userId, UUID moduleId) {
        int n = materials.findByUserIdAndModuleIdOrderByWeekNoAscCreatedAtDesc(userId, moduleId).size();
        return List.of(new Item("materials", "Lecture materials", n + (n == 1 ? " file" : " files"), "neutral", 50));
    }
}
