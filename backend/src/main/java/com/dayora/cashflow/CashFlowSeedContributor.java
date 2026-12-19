package com.dayora.cashflow;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** The demo user keeps a Rs. 2,000 safety buffer (E22-03). */
@Component
class CashFlowSeedContributor implements SeedContributor {

    private final CashFlowSettingsRepository settings;

    CashFlowSeedContributor(CashFlowSettingsRepository settings) {
        this.settings = settings;
    }

    @Override
    public int order() {
        return 80;
    }

    @Override
    public String name() {
        return "safe-to-spend settings";
    }

    @Override
    public void seed(SeedContext ctx) {
        CashFlowSettings s = new CashFlowSettings();
        s.setUserId(ctx.userId());
        s.setBuffer(new BigDecimal("2000.00"));
        settings.save(s);
    }
}
