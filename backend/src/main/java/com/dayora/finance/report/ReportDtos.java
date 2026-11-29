package com.dayora.finance.report;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Report payloads. They are Serializable because they are cached in Redis (E00-09). */
public final class ReportDtos {

    private ReportDtos() {
    }

    public enum Granularity { DAY, MONTH }

    public record CategorySlice(UUID categoryId, String name, String icon, String color, BigDecimal amount,
                                BigDecimal percent, long count) implements Serializable {
    }

    public record CategoryReport(LocalDate from, LocalDate to, BigDecimal total, List<CategorySlice> slices)
            implements Serializable {
    }

    public record TrendPoint(LocalDate period, String label, BigDecimal amount) implements Serializable {
    }

    /** {@code budgetLine} is the overall budget per point (monthly budget, or monthly / days for daily points). */
    public record TrendReport(LocalDate from, LocalDate to, Granularity granularity, List<TrendPoint> points,
                              BigDecimal budgetLine, BigDecimal average) implements Serializable {
    }

    public record CategoryComparison(UUID categoryId, String name, String color, BigDecimal thisMonth,
                                     BigDecimal lastMonth, BigDecimal change, BigDecimal changePercent,
                                     BigDecimal threeMonthAverage) implements Serializable {
    }

    public record MonthComparison(String month, String previousMonth, BigDecimal totalThisMonth,
                                  BigDecimal totalLastMonth, BigDecimal change, BigDecimal changePercent,
                                  List<CategoryComparison> categories) implements Serializable {
    }

    /** dayOfWeek 1 = Monday ... 7 = Sunday; hour 0-23 in the app time zone. */
    public record HeatCell(int dayOfWeek, int hour, BigDecimal amount, long count) implements Serializable {
    }

    public record Heatmap(LocalDate from, LocalDate to, UUID categoryId, BigDecimal max, List<HeatCell> cells,
                          String busiestSlot) implements Serializable {
    }

    public record MonthCashflow(String month, BigDecimal income, BigDecimal expense, BigDecimal net,
                                BigDecimal savingsRate) implements Serializable {
    }

    public record CashflowReport(List<MonthCashflow> months, BigDecimal totalIncome, BigDecimal totalExpense,
                                 BigDecimal averageSavingsRate) implements Serializable {
    }
}
