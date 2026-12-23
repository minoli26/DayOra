package com.dayora.timemoney.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.timemoney.service.TimeMoneyService;
import com.dayora.timemoney.service.TimeMoneyService.Overview;
import com.dayora.timemoney.service.TimeMoneyService.ReserveRequest;
import com.dayora.timemoney.service.TimeMoneyService.ReserveResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Time and money", description = "E25 time-money correlation engine")
@RestController
@RequestMapping("/api/time-money")
public class TimeMoneyController {

    private final TimeMoneyService service;

    public TimeMoneyController(TimeMoneyService service) {
        this.service = service;
    }

    @Operation(summary = "Busyness, correlations per category, weekly model and heavy-week warning")
    @GetMapping
    public Overview overview() {
        return service.overview(CurrentUser.id());
    }

    @Operation(summary = "Reserve the suggested amount for a heavy week in a savings goal")
    @PostMapping("/reserve")
    public ReserveResult reserve(@Valid @RequestBody ReserveRequest req) {
        return service.reserve(CurrentUser.id(), req.weekStart());
    }
}
