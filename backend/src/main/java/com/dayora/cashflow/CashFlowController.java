package com.dayora.cashflow;

import com.dayora.cashflow.CashFlowService.Overview;
import com.dayora.cashflow.CashFlowService.SafeToSpendDto;
import com.dayora.cashflow.CashFlowSettingsService.SettingsDto;
import com.dayora.cashflow.CashFlowSettingsService.SettingsRequest;
import com.dayora.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Safe to spend")
public class CashFlowController {

    private final CashFlowService cashFlow;
    private final CashFlowSettingsService settings;

    public CashFlowController(CashFlowService cashFlow, CashFlowSettingsService settings) {
        this.cashFlow = cashFlow;
        this.settings = settings;
    }

    @GetMapping("/safe-to-spend")
    public SafeToSpendDto safeToSpend() {
        return cashFlow.overview(CurrentUser.id()).safeToSpend();
    }

    @GetMapping("/cash-flow")
    public Overview overview() {
        return cashFlow.overview(CurrentUser.id());
    }

    @GetMapping("/safe-to-spend/settings")
    public SettingsDto settings() {
        return settings.get(CurrentUser.id());
    }

    @PutMapping("/safe-to-spend/settings")
    public SettingsDto saveSettings(@Valid @RequestBody SettingsRequest req) {
        return settings.save(CurrentUser.id(), req);
    }
}
