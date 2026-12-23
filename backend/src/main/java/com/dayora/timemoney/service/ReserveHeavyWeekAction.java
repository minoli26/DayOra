package com.dayora.timemoney.service;

import com.dayora.insight.domain.Insight;
import com.dayora.insight.service.InsightActionHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** "Reserve it" on the heavy-week insight: the one-tap reserve (E25-04). */
@Component
class ReserveHeavyWeekAction implements InsightActionHandler {

    private final TimeMoneyService service;

    ReserveHeavyWeekAction(TimeMoneyService service) {
        this.service = service;
    }

    @Override
    public String kind() {
        return "RESERVE_HEAVY_WEEK";
    }

    @Override
    public void act(UUID userId, Insight insight, JsonNode snapshot) {
        service.reserve(userId, LocalDate.parse(snapshot.get("weekStart").asText()));
    }
}
