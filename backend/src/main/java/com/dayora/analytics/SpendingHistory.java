package com.dayora.analytics;

import com.dayora.analytics.math.Expense;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.finance.transaction.service.CategoryService;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Loads a user's everyday expenses for the analyses. */
@Component
public class SpendingHistory {

    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final RecurringService recurring;
    private final AppClock clock;

    public SpendingHistory(TransactionRepository transactions, CategoryService categories, RecurringService recurring,
                           AppClock clock) {
        this.transactions = transactions;
        this.categories = categories;
        this.recurring = recurring;
        this.clock = clock;
    }

    /** Expenses of the last {@code days} days up to now, oldest first. */
    public List<Expense> last(UUID userId, int days) {
        LocalDate today = clock.today();
        LocalDate from = today.minusDays(days);
        Set<UUID> bills = recurring.settledTransactionIds(userId, from, today);
        Map<UUID, Category> cats = categories.all(userId);
        return transactions.findInRange(userId, List.of(Transaction.Type.EXPENSE), clock.startOfDay(from),
                        clock.startOfDay(today.plusDays(1))).stream()
                .filter(t -> t.getCategoryId() != null && cats.containsKey(t.getCategoryId()) && !bills.contains(t.getId()))
                .map(t -> expense(t, cats)).toList();
    }

    private Expense expense(Transaction t, Map<UUID, Category> cats) {
        UUID top = CategoryService.topLevelId(cats, t.getCategoryId());
        String label = t.getMerchant() != null && !t.getMerchant().isBlank() ? t.getMerchant()
                : t.getNote() == null ? "" : t.getNote();
        return new Expense(t.getId(), t.getAmount(), LocalDateTime.ofInstant(t.getOccurredAt(), clock.zone()), label,
                t.getCategoryId(), cats.get(t.getCategoryId()).getName(), top, cats.get(top).getName(), t.getWalletId());
    }
}
