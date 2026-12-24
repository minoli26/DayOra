package com.dayora.cashflow;

import com.dayora.cashflow.BalanceProjection.Point;
import com.dayora.cashflow.BalanceProjection.Shortage;
import com.dayora.cashflow.SafeToSpendCalculator.Horizon;
import com.dayora.cashflow.SafeToSpendCalculator.Result;
import com.dayora.cashflow.SpendingForecast.Forecast;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.dto.RecurringDtos.NextIncomeDto;
import com.dayora.finance.recurring.dto.RecurringDtos.UpcomingDto;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.finance.savings.service.SavingsService;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.service.TransactionQueries;
import com.dayora.finance.transaction.service.TransactionQueries.TxPoint;
import com.dayora.finance.transaction.service.WalletService;
import com.dayora.insight.service.ReservationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Gathers the figures for safe-to-spend and the forecast, and caches the result in Redis until something in the
 * user's finances changes (E22-02, see {@link CashFlowCache}).
 */
@Service
public class CashFlowService {

    public static final String CACHE = "cashFlow";
    static final int HISTORY_DAYS = 56;
    static final int ACTUAL_DAYS = 14;
    /** Bills are generated at most 60 days ahead, so the projection stops there. */
    static final int MAX_PROJECTION_DAYS = 60;

    private final WalletService wallets;
    private final RecurringService recurring;
    private final SavingsService savings;
    private final ReservationService reservations;
    private final TransactionQueries transactions;
    private final CashFlowSettingsService settings;
    private final AppClock clock;
    private final BigDecimal defaultWeekday;
    private final BigDecimal defaultWeekend;

    public CashFlowService(WalletService wallets, RecurringService recurring, SavingsService savings,
                           ReservationService reservations, TransactionQueries transactions,
                           CashFlowSettingsService settings, AppClock clock,
                           @Value("${dayora.forecast.default-weekday:600}") BigDecimal defaultWeekday,
                           @Value("${dayora.forecast.default-weekend:800}") BigDecimal defaultWeekend) {
        this.wallets = wallets;
        this.recurring = recurring;
        this.savings = savings;
        this.reservations = reservations;
        this.transactions = transactions;
        this.settings = settings;
        this.clock = clock;
        this.defaultWeekday = defaultWeekday;
        this.defaultWeekend = defaultWeekend;
    }

    /** A bill to pay before the next income, on the day it counts from (today when it is overdue). */
    public record BillMarker(LocalDate date, String name, BigDecimal amount) implements Serializable {
    }

    /**
     * @param reserved   money reserved for bills that are due after the next income
     * @param nextIncome day of the next income; an assumed date when {@code assumed}
     */
    public record SafeToSpendDto(BigDecimal perDay, BigDecimal available, BigDecimal shortfall, BigDecimal balance,
                                 BigDecimal fixedPayments, BigDecimal reserved, BigDecimal savings, BigDecimal buffer,
                                 int days, LocalDate nextIncome, String nextIncomeName, boolean assumed,
                                 BigDecimal spentToday) implements Serializable {
    }

    public record Overview(SafeToSpendDto safeToSpend, List<Point> actual, List<Point> projected,
                           List<BillMarker> bills, Forecast forecast, BigDecimal smoothingFactor, Shortage shortage)
            implements Serializable {
    }

    @Cacheable(cacheNames = CACHE,
            key = "#userId + ':' + @userCacheVersions.of('cashFlow', #userId) + ':' + @appClock.today()")
    public Overview overview(UUID userId) {
        LocalDate today = clock.today();
        CashFlowSettingsService.Values config = settings.values(userId);
        BigDecimal balance = wallets.totalBalance(userId);
        NextIncomeDto income = recurring.nextIncome(userId);
        Horizon horizon = SafeToSpendCalculator.horizon(today, income.date());

        List<BillMarker> bills = new ArrayList<>();
        Map<UUID, BigDecimal> reservedLater = new HashMap<>(reservations.byBill(userId));
        UpcomingDto upcoming = recurring.upcoming(userId, MAX_PROJECTION_DAYS);
        for (BillDto b : Stream.concat(upcoming.overdue().stream(), upcoming.upcoming().stream()).toList()) {
            if (b.direction() == RecurringItem.Direction.EXPENSE
                    && (b.dueDate().isBefore(horizon.until()) || !b.dueDate().isAfter(today))) {
                reservedLater.remove(b.id());
                bills.add(new BillMarker(b.dueDate().isBefore(today) ? today : b.dueDate(), b.name(), b.amount()));
            }
        }
        BigDecimal fixed = sum(bills.stream().map(BillMarker::amount));
        BigDecimal reserved = sum(reservedLater.values().stream());
        BigDecimal saved = sum(savings.list(userId).stream()
                .filter(g -> !config.excludedGoals().contains(g.id())).map(SavingsService.GoalDto::saved));
        Result safe = SafeToSpendCalculator.calculate(balance, fixed.add(reserved), saved, config.buffer(),
                horizon.days());

        Map<LocalDate, BigDecimal> everyday = new HashMap<>();
        Map<LocalDate, BigDecimal> net = new HashMap<>();
        LocalDate first = readHistory(userId, today, everyday, net);
        BigDecimal spentToday = everyday.getOrDefault(today, Money.ZERO);
        Forecast forecast = SpendingForecast.forecast(everyday, first, today.minusDays(1),
                config.smoothingFactor().doubleValue(), defaultWeekday, defaultWeekend);

        Map<LocalDate, BigDecimal> billsByDay = new HashMap<>();
        bills.forEach(b -> billsByDay.merge(b.date(), b.amount(), BigDecimal::add));
        LocalDate last = today.plusDays(MAX_PROJECTION_DAYS);
        List<Point> projected = BalanceProjection.project(balance, today,
                horizon.until().isAfter(last) ? last : horizon.until(), billsByDay, forecast, spentToday);
        return new Overview(new SafeToSpendDto(safe.perDay(), safe.available(), safe.shortfall(), balance, fixed,
                reserved, saved, config.buffer(), horizon.days(), horizon.until(), income.name(), horizon.assumed(),
                spentToday), actual(balance, today, net), projected, List.copyOf(bills), forecast,
                config.smoothingFactor(), BalanceProjection.shortage(projected, balance, today, billsByDay));
    }

    /** Fills everyday spending and net change per day; returns the first day with a transaction, or null. */
    private LocalDate readHistory(UUID userId, LocalDate today, Map<LocalDate, BigDecimal> everyday,
                                  Map<LocalDate, BigDecimal> net) {
        LocalDate from = today.minusDays(HISTORY_DAYS);
        Set<UUID> fixed = recurring.settledTransactionIds(userId, from, today);
        LocalDate first = null;
        for (TxPoint t : transactions.points(userId, List.of(Transaction.Type.EXPENSE, Transaction.Type.INCOME),
                clock.startOfDay(from), clock.startOfDay(today.plusDays(1)))) {
            LocalDate day = clock.toLocalDate(t.occurredAt());
            first = first == null ? day : first;
            boolean expense = t.type() == Transaction.Type.EXPENSE;
            net.merge(day, expense ? t.amount().negate() : t.amount(), BigDecimal::add);
            if (expense && !fixed.contains(t.id())) {
                everyday.merge(day, t.amount(), BigDecimal::add);
            }
        }
        return first;
    }

    /** Balance at the end of the last days, worked out backwards from today's balance. */
    private static List<Point> actual(BigDecimal balance, LocalDate today, Map<LocalDate, BigDecimal> net) {
        List<Point> out = new ArrayList<>();
        BigDecimal b = balance;
        for (int i = 0; i <= ACTUAL_DAYS; i++) {
            LocalDate d = today.minusDays(i);
            out.add(new Point(d, Money.of(b)));
            b = b.subtract(net.getOrDefault(d, BigDecimal.ZERO));
        }
        return List.copyOf(out.reversed());
    }

    private static BigDecimal sum(Stream<BigDecimal> values) {
        return Money.of(values.reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
