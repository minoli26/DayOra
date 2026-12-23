package com.dayora.balance.service;

import com.dayora.common.spi.TodaySmartSource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Today card: the Life Balance Score, its change and the weakest area (E26-04, E26-05). */
@Component
class LifeBalanceCard implements TodaySmartSource {

    private final LifeBalanceService service;

    LifeBalanceCard(LifeBalanceService service) {
        this.service = service;
    }

    @Override
    public int order() {
        return 12;
    }

    @Override
    public List<SmartCard> cards(UUID userId) {
        var o = service.glance(userId);
        var week = o.current() != null && o.current().score() != null ? o.current() : o.lastWeek();
        if (week == null || week.score() == null) {
            return List.of();
        }
        int s = week.score();
        String change = o.change() == null ? "" : o.change() > 0 ? " (+" + o.change() + ")" : o.change() < 0
                ? " (" + o.change() + ")" : " (=)";
        String reason = o.weakest() == null ? "All four areas look balanced this week."
                : "Weakest area: " + o.weakest().dimension().label() + " at " + o.weakest().score() + ". "
                + o.weakest().title() + ".";
        Tone tone = s >= 70 ? Tone.GOOD : s >= 50 ? Tone.NEUTRAL : s >= 35 ? Tone.WARNING : Tone.DANGER;
        return List.of(new SmartCard("life-balance", "Life Balance", s + "/100" + change, reason, tone, "/life-balance"));
    }
}
