package com.dayora.finance.transaction.event;

import java.util.UUID;

/**
 * Published just before a transaction is deleted, inside the same database transaction. Modules that link to a
 * transaction undo their part here with a plain {@code @EventListener}, so both changes are saved or neither is.
 */
public record TransactionDeletingEvent(UUID userId, UUID transactionId) {
}
