package com.dayora.finance.budget.service;

import com.dayora.common.domain.Money;
import com.dayora.finance.budget.domain.Budget;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/** Pure, deterministic budget arithmetic (unit-tested; no Spring, no database). */
public final class BudgetMath {

    public static final List<Integer> THRESHOLDS = List.of(50, 80, 100);

    private BudgetMath() {
    }

    /** A budget period: [start, end) in local dates. Weeks start on Monday. */
    public record Window(LocalDate start, LocalDate endExclusive) {

        public LocalDate endInclusive() {
            return endExclusive.minusDays(1);
        }
    }

    public enum Status { OK, WARNING, OVER }

    public record Progress(BigDecimal available, BigDecimal spent, BigDecimal remaining, BigDecimal percentUsed,
                           Status status) {
    }

    public static Window window(Budget.Period period, LocalDate day) {
        return switch (period) {
            case WEEKLY -> {
                LocalDate start = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new Window(start, start.plusWeeks(1));
            }
            case MONTHLY -> {
                LocalDate start = day.withDayOfMonth(1);
                yield new Window(start, start.plusMonths(1));
            }
        };
    }

    public static Window previous(Budget.Period period, Window current) {
        return window(period, current.start().minusDays(1));
    }

    /** Unused amount of the previous period, carried only when rollover is on (E03-04). Never negative. */
    public static BigDecimal carried(boolean rollover, BigDecimal amount, BigDecimal previousSpent) {
        if (!rollover) {
            return Money.ZERO;
        }
        BigDecimal unused = amount.subtract(Money.nz(previousSpent));
        return unused.signum() > 0 ? Money.of(unused) : Money.ZERO;
    }

    /** Spent, remaining and % used; status turns WARNING at 80 % and OVER at 100 % (E03-02). */
    public static Progress progress(BigDecimal amount, BigDecimal carried, BigDecimal spent) {
        BigDecimal available = Money.of(amount.add(Money.nz(carried)));
        BigDecimal used = Money.of(spent);
        BigDecimal percent = Money.percent(used, available);
        Status status = percent.compareTo(BigDecimal.valueOf(100)) >= 0 ? Status.OVER
                : percent.compareTo(BigDecimal.valueOf(80)) >= 0 ? Status.WARNING : Status.OK;
        return new Progress(available, used, Money.of(available.subtract(used)), percent, status);
    }

    /** Thresholds reached by the given percentage. */
    public static List<Integer> reachedThresholds(BigDecimal percentUsed) {
        return THRESHOLDS.stream().filter(t -> percentUsed.compareTo(BigDecimal.valueOf(t)) >= 0).toList();
    }
}
