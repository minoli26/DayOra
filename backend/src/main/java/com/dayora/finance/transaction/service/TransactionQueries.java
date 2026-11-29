package com.dayora.finance.transaction.service;

import com.dayora.common.domain.Money;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Read-only queries over transactions for other finance features (budgets, reports, goals, insights).
 * Other modules use this service instead of the transaction repository.
 */
@Service
@Transactional(readOnly = true)
public class TransactionQueries {

    /** Lightweight row used for aggregation in reports. */
    public record TxPoint(UUID id, Transaction.Type type, BigDecimal amount, UUID categoryId, Instant occurredAt,
                          String note, String merchant) {
    }

    private static final List<UUID> NONE = List.of(new UUID(0, 0));

    private final TransactionRepository transactions;

    public TransactionQueries(TransactionRepository transactions) {
        this.transactions = transactions;
    }

    /** Total expenses in [from, to). {@code categoryIds == null} means all categories. */
    public BigDecimal sumExpenses(UUID userId, Collection<UUID> categoryIds, Instant from, Instant to) {
        boolean all = categoryIds == null;
        Collection<UUID> ids = all || categoryIds.isEmpty() ? NONE : categoryIds;
        return Money.of(transactions.sumExpenses(userId, from, to, all, ids));
    }

    /** Total income and expenses in [from, to). */
    public record Totals(BigDecimal expense, BigDecimal income) {
    }

    public Totals totals(UUID userId, Instant from, Instant to) {
        BigDecimal income = points(userId, List.of(Transaction.Type.INCOME), from, to).stream()
                .map(TxPoint::amount).reduce(Money.ZERO, BigDecimal::add);
        return new Totals(sumExpenses(userId, null, from, to), Money.of(income));
    }

    public List<TxPoint> points(UUID userId, Collection<Transaction.Type> types, Instant from, Instant to) {
        return transactions.findInRange(userId, types, from, to).stream()
                .map(t -> new TxPoint(t.getId(), t.getType(), t.getAmount(), t.getCategoryId(), t.getOccurredAt(),
                        t.getNote(), t.getMerchant()))
                .toList();
    }
}
