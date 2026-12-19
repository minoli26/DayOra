package com.dayora.insight.service;

import com.dayora.common.spi.TodaySmartSource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** The two most important insights on the Today page, each with its reason (E20-05). */
@Component
class InsightSmartCards implements TodaySmartSource {

    private static final int SHOWN = 2;

    private final InsightService insights;

    InsightSmartCards(InsightService insights) {
        this.insights = insights;
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public List<SmartCard> cards(UUID userId) {
        return insights.feed(userId, null, null, false).stream().limit(SHOWN)
                .map(i -> new SmartCard("insight-" + i.id(), i.title(), null, i.message() + " Why: " + i.reason(),
                        switch (i.severity()) {
                            case INFO -> Tone.NEUTRAL;
                            case WARNING -> Tone.WARNING;
                            case CRITICAL -> Tone.DANGER;
                        }, "/insights")).toList();
    }
}
