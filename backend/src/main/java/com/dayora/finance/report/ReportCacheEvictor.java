package com.dayora.finance.report;

import com.dayora.finance.transaction.event.TransactionChangedEvent;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** E00-09: report caches are evicted whenever a transaction changes, so charts are never stale. */
@Component
public class ReportCacheEvictor {

    @EventListener
    @CacheEvict(cacheNames = ReportService.CACHE, allEntries = true)
    public void onTransactionChanged(TransactionChangedEvent event) {
        // eviction happens through the annotation
    }
}
