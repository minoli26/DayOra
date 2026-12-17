package com.dayora.finance.transaction.event;

import com.dayora.finance.transaction.domain.Transaction;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published whenever a transaction is created, updated or deleted. Budgets (alerts), reports
 * (cache eviction) and, later, the Insight Engine react to it.
 */
public record TransactionChangedEvent(UUID userId, UUID transactionId, Change change, Transaction.Type type,
                                      UUID categoryId, Instant occurredAt) {

    public enum Change { CREATED, UPDATED, DELETED }
}
