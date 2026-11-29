package com.dayora.finance.budget.dto;

import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.service.BudgetMath;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class BudgetDtos {

    private BudgetDtos() {
    }

    public record BudgetRequest(
            UUID categoryId,
            @NotNull Budget.Period period,
            @NotNull @DecimalMin(value = "1.00", message = "must be at least 1") @Digits(integer = 12, fraction = 2)
            BigDecimal amount,
            boolean rollover) {
    }

    public record BudgetUpdateRequest(
            @DecimalMin(value = "1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            Boolean rollover,
            Boolean active) {
    }

    public record BudgetDto(
            UUID id,
            UUID categoryId,
            String categoryName,
            String categoryIcon,
            String categoryColor,
            Budget.Period period,
            BigDecimal amount,
            boolean rollover,
            boolean active,
            LocalDate periodStart,
            LocalDate periodEnd,
            BigDecimal carriedOver,
            BigDecimal available,
            BigDecimal spent,
            BigDecimal remaining,
            BigDecimal percentUsed,
            BudgetMath.Status status,
            List<Integer> alertsSent) {
    }

    public record SuggestionDto(
            UUID categoryId,
            String categoryName,
            String categoryIcon,
            String categoryColor,
            List<BigDecimal> lastMonths,
            BigDecimal average,
            BigDecimal trendPerMonth,
            BigDecimal suggestedMonthly,
            BigDecimal suggestedWeekly,
            String explanation) {
    }
}
