package com.dayora.analytics.action;

import com.dayora.insight.domain.Insight;
import com.dayora.insight.service.InsightActionHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** "Yes, it's right": nothing to change, the insight is marked as handled and does not come back (E23-01). */
@Component
class ConfirmExpenseAction implements InsightActionHandler {

    @Override
    public String kind() {
        return "CONFIRM_EXPENSE";
    }

    @Override
    public void act(UUID userId, Insight insight, JsonNode snapshot) {
        // the engine keeps handled insights closed
    }
}
