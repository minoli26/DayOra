package com.dayora.insight.service;

import com.dayora.insight.domain.Insight;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** "Reserve now" of the payment-reserve rule (E21-05). */
@Component
class ReserveBillAction implements InsightActionHandler {

    private final ReservationService reservations;

    ReserveBillAction(ReservationService reservations) {
        this.reservations = reservations;
    }

    @Override
    public String kind() {
        return "RESERVE_BILL";
    }

    @Override
    public void act(UUID userId, Insight insight, JsonNode snapshot) {
        reservations.reserve(userId, UUID.fromString(snapshot.get("billId").asText()));
    }
}
