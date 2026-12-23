package com.dayora.balance.web;

import com.dayora.balance.service.LifeBalanceService;
import com.dayora.balance.service.LifeBalanceService.Overview;
import com.dayora.balance.service.LifeBalanceService.WeightsDto;
import com.dayora.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Life balance", description = "E26 Life Balance Score")
@RestController
@RequestMapping("/api/life-balance")
public class LifeBalanceController {

    private final LifeBalanceService service;

    public LifeBalanceController(LifeBalanceService service) {
        this.service = service;
    }

    @Operation(summary = "This week so far, last week, 12-week history, weights and the weakest area")
    @GetMapping
    public Overview overview() {
        return service.overview(CurrentUser.id());
    }

    @Operation(summary = "Save custom weights; the four must add up to 100")
    @PutMapping("/weights")
    public Overview weights(@Valid @RequestBody WeightsDto req) {
        service.saveWeights(CurrentUser.id(), req);
        return service.overview(CurrentUser.id());
    }
}
