package com.dayora.finance.recurring.domain;

import com.dayora.common.domain.UserOwnedEntity;
import com.dayora.common.event.EntityChangePublisher;
import com.dayora.finance.transaction.domain.Transaction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * A repeating payment (boarding fee, electricity, subscription, instalment - E04-01) or a repeating income
 * (salary, allowance - E04-05).
 * <ul>
 *     <li>MONTHLY: {@code dueDay} is the day of month 1-31 (clamped to the month length)</li>
 *     <li>WEEKLY: {@code dueDay} is the ISO day of week 1 (Mon) - 7 (Sun)</li>
 *     <li>YEARLY: {@code dueMonth} 1-12 and {@code dueDay} day of month</li>
 * </ul>
 */
@Getter
@Setter
@Entity
@EntityListeners(EntityChangePublisher.class)
@Table(name = "recurring_items")
public class RecurringItem extends UserOwnedEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction = Direction.EXPENSE;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "amount_type", nullable = false)
    private AmountType amountType = AmountType.FIXED;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "income_type")
    private Transaction.IncomeType incomeType;

    @Column(name = "wallet_id")
    private UUID walletId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Frequency frequency = Frequency.MONTHLY;

    @Column(name = "due_day", nullable = false)
    private short dueDay;

    @Column(name = "due_month")
    private Short dueMonth;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "reminder_offsets", nullable = false)
    private String reminderOffsets = "3,1";

    @Column(nullable = false)
    private boolean active = true;

    public List<Integer> reminderOffsetList() {
        if (reminderOffsets == null || reminderOffsets.isBlank()) {
            return List.of();
        }
        return Arrays.stream(reminderOffsets.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(Integer::parseInt).distinct().sorted((a, b) -> b - a).toList();
    }

    public enum Direction { EXPENSE, INCOME }

    public enum AmountType { FIXED, ESTIMATED }

    public enum Frequency { WEEKLY, MONTHLY, YEARLY }
}
