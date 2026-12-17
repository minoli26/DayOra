package com.dayora.finance.recurring.dto;

import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.transaction.domain.Transaction;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class RecurringDtos {

    private RecurringDtos() {
    }

    public record RecurringRequest(
            @NotBlank @Size(max = 80) String name,
            @NotNull RecurringItem.Direction direction,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            RecurringItem.AmountType amountType,
            UUID categoryId,
            Transaction.IncomeType incomeType,
            UUID walletId,
            @NotNull RecurringItem.Frequency frequency,
            @NotNull @Min(1) @Max(31) Integer dueDay,
            @Min(1) @Max(12) Integer dueMonth,
            @NotNull LocalDate startDate,
            LocalDate endDate,
            @Pattern(regexp = "^$|^\\d{1,2}(,\\d{1,2}){0,4}$", message = "use days like 3,1") String reminderOffsets,
            Boolean active) {
    }

    public record RecurringDto(
            UUID id, String name, RecurringItem.Direction direction, BigDecimal amount,
            RecurringItem.AmountType amountType, UUID categoryId, String categoryName, String categoryIcon,
            String categoryColor, Transaction.IncomeType incomeType, UUID walletId, RecurringItem.Frequency frequency,
            int dueDay, Integer dueMonth, LocalDate startDate, LocalDate endDate, List<Integer> reminderOffsets,
            boolean active, LocalDate nextDueDate) {
    }

    /**
     * A generated bill / expected income. {@code displayStatus}: for bills PENDING, OVERDUE, PAID, SKIPPED;
     * for income EXPECTED, LATE, RECEIVED, SKIPPED.
     */
    public record BillDto(
            UUID id, UUID recurringId, String name, RecurringItem.Direction direction,
            RecurringItem.AmountType amountType, LocalDate dueDate, BigDecimal amount, String displayStatus,
            boolean overdue, long daysUntilDue, UUID transactionId, String categoryIcon, String categoryColor) {
    }

    public record UpcomingDto(int days, BigDecimal totalToPay, BigDecimal totalExpectedIncome,
                              List<BillDto> overdue, List<BillDto> upcoming) {
    }

    public record SettleRequest(
            @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            UUID walletId,
            LocalDate date) {
    }

    /** Event shape compatible with FullCalendar (used now by the bills page, later by the unified calendar). */
    public record CalendarEventDto(UUID id, String title, LocalDate start, boolean allDay, String color,
                                   String sourceType, UUID sourceId, BigDecimal amount, String status) {
    }

    public record NextIncomeDto(LocalDate date, BigDecimal amount, String name, String source) {
    }
}
