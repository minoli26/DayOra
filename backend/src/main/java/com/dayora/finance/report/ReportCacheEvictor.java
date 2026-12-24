package com.dayora.finance.report;

import com.dayora.common.cache.UserCacheVersions;
import com.dayora.common.event.EntityChangedEvent;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;

/**
 * E00-09: a user's cached reports are dropped as soon as a change to their transactions, categories or budgets is
 * committed, before open pages are told to read them again. Other users keep their cache.
 */
@Component
public class ReportCacheEvictor {

    private static final Set<String> RELEVANT = Set.of("Category", "Budget");

    private final UserCacheVersions versions;

    public ReportCacheEvictor(UserCacheVersions versions) {
        this.versions = versions;
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onTransactionChanged(TransactionChangedEvent event) {
        versions.bump(ReportService.CACHE, event.userId());
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @TransactionalEventListener(fallbackExecution = true)
    public void onEntityChanged(EntityChangedEvent event) {
        if (RELEVANT.contains(event.entity())) {
            versions.bump(ReportService.CACHE, event.userId());
        }
    }
}
