package com.dayora.analytics.action;

import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringRequest;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.insight.domain.Insight;
import com.dayora.insight.service.InsightActionHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Turns a detected subscription into a monthly recurring payment with one tap (E23-04). */
@Component
class CreateRecurringAction implements InsightActionHandler {

    private final RecurringService recurring;

    CreateRecurringAction(RecurringService recurring) {
        this.recurring = recurring;
    }

    @Override
    public String kind() {
        return "CREATE_RECURRING";
    }

    @Override
    public void act(UUID userId, Insight insight, JsonNode s) {
        String name = s.get("name").asText();
        LocalDate lastPaid = LocalDate.parse(s.get("lastPaid").asText());
        recurring.create(userId, new RecurringRequest(name.length() > 80 ? name.substring(0, 80) : name,
                RecurringItem.Direction.EXPENSE, s.get("amount").decimalValue(), RecurringItem.AmountType.FIXED,
                UUID.fromString(s.get("categoryId").asText()), null, UUID.fromString(s.get("walletId").asText()),
                RecurringItem.Frequency.MONTHLY, lastPaid.getDayOfMonth(), null,
                // the payment already made this month must not become a bill again
                lastPaid.plusDays(15), null, null, true));
    }
}
