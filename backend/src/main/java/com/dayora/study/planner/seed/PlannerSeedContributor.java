package com.dayora.study.planner.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.planner.domain.PlanBlock;
import com.dayora.study.planner.engine.Preferences;
import com.dayora.study.planner.service.PlannerService;
import com.dayora.study.planner.service.PlannerService.BlockDto;
import com.dayora.study.planner.service.PlannerService.SettingsRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Demo study plan (E24): evening and afternoon preferences, a generated week, the first blocks accepted into the
 * calendar and the rest left as a proposal to review. Runs after the calendar so lectures and shifts are known.
 */
@Component
class PlannerSeedContributor implements SeedContributor {

    private final PlannerService planner;

    PlannerSeedContributor(PlannerService planner) {
        this.planner = planner;
    }

    @Override
    public int order() {
        return 72;
    }

    @Override
    public String name() {
        return "study plan";
    }

    @Override
    public void seed(SeedContext ctx) {
        planner.saveSettings(ctx.userId(), new SettingsRequest(
                List.of(Preferences.Window.AFTERNOON, Preferences.Window.EVENING), 240, 60, 15, 7, true, true));
        planner.generate(ctx.userId());
        List<BlockDto> proposed = planner.view(ctx.userId()).blocks().stream()
                .filter(b -> b.status() == PlanBlock.Status.PROPOSED).toList();
        List<UUID> first = proposed.stream().limit(3).map(BlockDto::id).toList();
        if (!first.isEmpty()) {
            planner.accept(ctx.userId(), first);
        }
    }
}
