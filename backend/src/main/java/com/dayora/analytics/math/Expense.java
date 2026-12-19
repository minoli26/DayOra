package com.dayora.analytics.math;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An everyday expense as the analyses see it. Paid bills are left out: they are planned and already known.
 *
 * @param label       merchant, or the note when there is no merchant; empty when there is neither
 * @param topId       top-level category
 */
public record Expense(UUID id, BigDecimal amount, LocalDateTime at, String label, UUID categoryId, String category,
                      UUID topId, String topCategory, UUID walletId) {

    public LocalDate date() {
        return at.toLocalDate();
    }
}
