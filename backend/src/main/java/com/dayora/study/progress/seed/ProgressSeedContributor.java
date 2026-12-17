package com.dayora.study.progress.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.SemesterDto;
import com.dayora.study.progress.service.ProgressService;
import org.springframework.stereotype.Component;

import java.util.List;

/** Final grades for last semester so the demo shows a cumulative GPA (E00-11 + E14). */
@Component
public class ProgressSeedContributor implements SeedContributor {

    private final AcademicService academic;
    private final ProgressService progress;

    public ProgressSeedContributor(AcademicService academic, ProgressService progress) {
        this.academic = academic;
        this.progress = progress;
    }

    @Override
    public int order() {
        return 35;
    }

    @Override
    public String name() {
        return "past results";
    }

    @Override
    public void seed(SeedContext ctx) {
        List<String> grades = List.of("A-", "B+", "A", "B");
        int i = 0;
        for (SemesterDto s : academic.listSemesters(ctx.userId())) {
            if (s.active()) {
                continue;
            }
            for (var m : academic.listModules(ctx.userId(), s.id())) {
                progress.setResult(ctx.userId(), m.id(), new ProgressService.ResultRequest(grades.get(i++ % grades.size()),
                        null));
            }
        }
    }
}
