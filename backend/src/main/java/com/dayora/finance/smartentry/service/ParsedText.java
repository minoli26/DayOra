package com.dayora.finance.smartentry.service;

import com.dayora.finance.transaction.domain.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What a parser could read from a sentence or a receipt. Any field may be null when it was not found.
 *
 * @param description the words left after amount, date, payment and merchant were removed - used for categorising
 */
public record ParsedText(Transaction.Type type, BigDecimal amount, LocalDate date, String merchant,
                         Transaction.PaymentMethod paymentMethod, String description, List<String> warnings) {

    public boolean hasAmount() {
        return amount != null && amount.signum() > 0;
    }
}
