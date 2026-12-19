package com.dayora.analytics;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.repository.TransactionRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Gives the demo user one mistyped lunch (E23-01) and starts the analysis. The finance seed already contains a monthly
 * data package and late rides for the other detectors.
 */
@Component
class AnalyticsSeedContributor implements SeedContributor {

    private final TransactionRepository transactions;
    private final ApplicationEventPublisher events;

    AnalyticsSeedContributor(TransactionRepository transactions, ApplicationEventPublisher events) {
        this.transactions = transactions;
        this.events = events;
    }

    @Override
    public int order() {
        return 90;
    }

    @Override
    public String name() {
        return "analytics";
    }

    @Override
    public void seed(SeedContext ctx) {
        LocalDate from = ctx.today().minusDays(6);
        transactions.findInRange(ctx.userId(), List.of(Transaction.Type.EXPENSE), from.atStartOfDay(ctx.zone()).toInstant(),
                        ctx.today().atStartOfDay(ctx.zone()).toInstant()).stream()
                .filter(t -> "Canteen lunch".equals(t.getNote())).max(Comparator.comparing(Transaction::getOccurredAt))
                .ifPresent(t -> t.setAmount(t.getAmount().multiply(BigDecimal.TEN)));
        events.publishEvent(new AnalyticsJob.AnalysisRequested(ctx.userId()));
    }
}
