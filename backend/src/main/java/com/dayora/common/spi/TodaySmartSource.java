package com.dayora.common.spi;

import java.util.List;
import java.util.UUID;

/**
 * A smart feature that shows a card on the Today page (E20-05): insights, safe-to-spend, later the Life Balance
 * Score. A card appears as soon as a feature provides a bean, so the dashboard never depends on those epics.
 */
public interface TodaySmartSource {

    enum Tone { NEUTRAL, GOOD, WARNING, DANGER }

    /**
     * @param id     stable id of the card
     * @param value  the main figure, e.g. "Rs. 850 a day"; may be null
     * @param reason why the user sees this (NFR Explainability); never blank
     * @param link   page with the details
     */
    record SmartCard(String id, String title, String value, String reason, Tone tone, String link) {
    }

    /** Lower comes first. */
    int order();

    List<SmartCard> cards(UUID userId);
}
