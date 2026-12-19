package com.dayora.insight.service;

import com.dayora.insight.domain.Insight;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

/** Carries out the button of an insight, e.g. "Reserve now". Action kinds without a handler only open a page. */
public interface InsightActionHandler {

    String kind();

    void act(UUID userId, Insight insight, JsonNode snapshot);
}
