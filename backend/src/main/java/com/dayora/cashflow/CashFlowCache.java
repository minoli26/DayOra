package com.dayora.cashflow;

import com.dayora.cashflow.CashFlowSettingsService.CashFlowSettingsChanged;
import com.dayora.common.event.EntityChangedEvent;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import com.dayora.insight.rule.Trigger;
import com.dayora.insight.service.InsightEvents;
import com.dayora.notification.live.LiveUpdates;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.UUID;

/**
 * Drops the cached safe-to-spend as soon as a finance change is committed, before anyone else reacts to it, and
 * tells open tabs to fetch the new amount (E22-02).
 */
@Component
public class CashFlowCache {

    private static final Set<String> RELEVANT = Set.of("BillInstance", "RecurringItem", "SavingsGoal",
            "GoalContribution", "BillReservation", "Wallet", "UserProfile");

    private final CacheManager caches;
    private final LiveUpdates live;
    private final InsightEvents insights;
    private final AppClock clock;

    public CashFlowCache(CacheManager caches, LiveUpdates live, InsightEvents insights, AppClock clock) {
        this.caches = caches;
        this.live = live;
        this.insights = insights;
        this.clock = clock;
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onTransaction(TransactionChangedEvent e) {
        changed(e.userId());
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onEntity(EntityChangedEvent e) {
        if (RELEVANT.contains(e.entity())) {
            changed(e.userId());
        }
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onSettings(CashFlowSettingsChanged e) {
        changed(e.userId());
        insights.submit(e.userId(), Trigger.SAVINGS);
    }

    private void changed(UUID userId) {
        Cache cache = caches.getCache(CashFlowService.CACHE);
        if (cache != null) {
            cache.evict(userId + ":" + clock.today());
        }
        live.publish(userId, "SAFE_TO_SPEND", null);
    }
}
