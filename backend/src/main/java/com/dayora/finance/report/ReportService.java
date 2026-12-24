package com.dayora.finance.report;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.service.BudgetService;
import com.dayora.finance.report.ReportDtos.CashflowReport;
import com.dayora.finance.report.ReportDtos.CategoryComparison;
import com.dayora.finance.report.ReportDtos.CategoryReport;
import com.dayora.finance.report.ReportDtos.CategorySlice;
import com.dayora.finance.report.ReportDtos.Granularity;
import com.dayora.finance.report.ReportDtos.HeatCell;
import com.dayora.finance.report.ReportDtos.Heatmap;
import com.dayora.finance.report.ReportDtos.MonthCashflow;
import com.dayora.finance.report.ReportDtos.MonthComparison;
import com.dayora.finance.report.ReportDtos.TrendPoint;
import com.dayora.finance.report.ReportDtos.TrendReport;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionQueries;
import com.dayora.finance.transaction.service.TransactionQueries.TxPoint;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Spending analytics for the reports page (E07-01 .. E07-05). Results are cached per user and parameters. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    public static final String CACHE = "reports";
    private static final int MAX_DAYS = 400;
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final TransactionQueries queries;
    private final CategoryService categories;
    private final BudgetService budgets;
    private final AppClock clock;

    public ReportService(TransactionQueries queries, CategoryService categories, BudgetService budgets,
                         AppClock clock) {
        this.queries = queries;
        this.categories = categories;
        this.budgets = budgets;
        this.clock = clock;
    }

    /** E07-01: spending per top-level category (sub-categories rolled up). */
    @Cacheable(cacheNames = CACHE,
            key = "'cat:' + #userId + ':' + @userCacheVersions.of('reports', #userId) + ':' + #from + ':' + #to")
    public CategoryReport byCategory(UUID userId, LocalDate from, LocalDate to) {
        checkRange(from, to);
        Map<UUID, Category> all = categories.all(userId);
        Map<UUID, BigDecimal> totals = new HashMap<>();
        Map<UUID, Long> counts = new HashMap<>();
        for (TxPoint p : expenses(userId, from, to)) {
            UUID top = CategoryService.topLevelId(all, p.categoryId());
            totals.merge(top, p.amount(), BigDecimal::add);
            counts.merge(top, 1L, Long::sum);
        }
        BigDecimal total = totals.values().stream().reduce(Money.ZERO, BigDecimal::add);
        List<CategorySlice> slices = totals.entrySet().stream().map(e -> {
                    Category c = all.get(e.getKey());
                    return new CategorySlice(e.getKey(), c == null ? "Unknown" : c.getName(),
                            c == null ? "circle" : c.getIcon(), c == null ? "#64748b" : c.getColor(),
                            Money.of(e.getValue()), Money.percent(e.getValue(), total), counts.get(e.getKey()));
                })
                .sorted(Comparator.comparing(CategorySlice::amount).reversed())
                .toList();
        return new CategoryReport(from, to, Money.of(total), slices);
    }

    /** E07-02: daily or monthly spending with the overall budget line. */
    @Cacheable(cacheNames = CACHE,
            key = "'trend:' + #userId + ':' + @userCacheVersions.of('reports', #userId) + ':' + #from + ':' + #to + ':' + #granularity")
    public TrendReport trend(UUID userId, LocalDate from, LocalDate to, Granularity granularity) {
        checkRange(from, to);
        Map<LocalDate, BigDecimal> buckets = new LinkedHashMap<>();
        if (granularity == Granularity.DAY) {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                buckets.put(d, Money.ZERO);
            }
        } else {
            for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
                buckets.put(m.atDay(1), Money.ZERO);
            }
        }
        for (TxPoint p : expenses(userId, from, to)) {
            LocalDate d = clock.toLocalDate(p.occurredAt());
            LocalDate key = granularity == Granularity.DAY ? d : d.withDayOfMonth(1);
            buckets.merge(key, p.amount(), BigDecimal::add);
        }
        List<TrendPoint> points = buckets.entrySet().stream()
                .map(e -> new TrendPoint(e.getKey(), granularity == Granularity.DAY
                        ? e.getKey().getDayOfMonth() + " " + e.getKey().getMonth().getDisplayName(TextStyle.SHORT,
                        Locale.ENGLISH) : e.getKey().format(MONTH_LABEL), Money.of(e.getValue())))
                .toList();
        BigDecimal avg = points.isEmpty() ? Money.ZERO : points.stream().map(TrendPoint::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(points.size()), 2,
                        RoundingMode.HALF_UP);
        return new TrendReport(from, to, granularity, points, budgetLine(userId, granularity), avg);
    }

    /** E07-03: this month vs last month per category, plus the 3-month average. */
    @Cacheable(cacheNames = CACHE,
            key = "'cmp:' + #userId + ':' + @userCacheVersions.of('reports', #userId) + ':' + #month")
    public MonthComparison monthComparison(UUID userId, YearMonth month) {
        Map<UUID, Category> all = categories.all(userId);
        Map<UUID, BigDecimal> current = topTotals(userId, all, month);
        Map<UUID, BigDecimal> previous = topTotals(userId, all, month.minusMonths(1));
        Map<UUID, BigDecimal> prev2 = topTotals(userId, all, month.minusMonths(2));
        Map<UUID, BigDecimal> prev3 = topTotals(userId, all, month.minusMonths(3));
        Set<UUID> ids = new java.util.LinkedHashSet<>();
        ids.addAll(current.keySet());
        ids.addAll(previous.keySet());
        List<CategoryComparison> rows = new ArrayList<>();
        for (UUID id : ids) {
            BigDecimal now = current.getOrDefault(id, Money.ZERO);
            BigDecimal before = previous.getOrDefault(id, Money.ZERO);
            BigDecimal avg3 = before.add(prev2.getOrDefault(id, Money.ZERO)).add(prev3.getOrDefault(id, Money.ZERO))
                    .divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
            Category c = all.get(id);
            rows.add(new CategoryComparison(id, c == null ? "Unknown" : c.getName(),
                    c == null ? "#64748b" : c.getColor(), Money.of(now), Money.of(before),
                    Money.of(now.subtract(before)), changePercent(now, before), avg3));
        }
        rows.sort(Comparator.comparing(CategoryComparison::thisMonth).reversed());
        BigDecimal totalNow = sum(current);
        BigDecimal totalBefore = sum(previous);
        return new MonthComparison(month.toString(), month.minusMonths(1).toString(), totalNow, totalBefore,
                Money.of(totalNow.subtract(totalBefore)), changePercent(totalNow, totalBefore), rows);
    }

    /** E07-04: spending by day of week and hour of day. */
    @Cacheable(cacheNames = CACHE,
            key = "'heat:' + #userId + ':' + @userCacheVersions.of('reports', #userId) + ':' + #from + ':' + #to + ':' + #categoryId")
    public Heatmap heatmap(UUID userId, LocalDate from, LocalDate to, UUID categoryId) {
        checkRange(from, to);
        Set<UUID> filter = categoryId == null ? null : categories.descendantIds(userId, categoryId);
        BigDecimal[][] amounts = new BigDecimal[7][24];
        long[][] counts = new long[7][24];
        for (TxPoint p : expenses(userId, from, to)) {
            if (filter != null && !filter.contains(p.categoryId())) {
                continue;
            }
            ZonedDateTime t = p.occurredAt().atZone(clock.zone());
            int d = t.getDayOfWeek().getValue() - 1;
            int h = t.getHour();
            amounts[d][h] = Money.nz(amounts[d][h]).add(p.amount());
            counts[d][h]++;
        }
        List<HeatCell> cells = new ArrayList<>();
        BigDecimal max = Money.ZERO;
        HeatCell busiest = null;
        for (int d = 0; d < 7; d++) {
            for (int h = 0; h < 24; h++) {
                HeatCell cell = new HeatCell(d + 1, h, Money.of(amounts[d][h]), counts[d][h]);
                cells.add(cell);
                if (cell.amount().compareTo(max) > 0) {
                    max = cell.amount();
                    busiest = cell;
                }
            }
        }
        String busiestSlot = busiest == null ? null
                : DayOfWeek.of(busiest.dayOfWeek()).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " "
                + String.format("%02d:00-%02d:00", busiest.hour(), (busiest.hour() + 1) % 24);
        return new Heatmap(from, to, categoryId, max, cells, busiestSlot);
    }

    /** E07-05: monthly income vs expense and savings rate = (income - expense) / income. */
    @Cacheable(cacheNames = CACHE,
            key = "'cash:' + #userId + ':' + @userCacheVersions.of('reports', #userId) + ':' + #months")
    public CashflowReport cashflow(UUID userId, int months) {
        int n = Math.min(Math.max(months, 1), 24);
        YearMonth last = YearMonth.from(clock.today());
        YearMonth first = last.minusMonths(n - 1L);
        Map<YearMonth, BigDecimal[]> byMonth = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            byMonth.put(m, new BigDecimal[]{Money.ZERO, Money.ZERO});
        }
        for (TxPoint p : queries.points(userId, List.of(Transaction.Type.INCOME, Transaction.Type.EXPENSE),
                clock.startOfDay(first.atDay(1)), clock.startOfDay(last.plusMonths(1).atDay(1)))) {
            YearMonth m = YearMonth.from(clock.toLocalDate(p.occurredAt()));
            BigDecimal[] pair = byMonth.get(m);
            if (pair != null) {
                int i = p.type() == Transaction.Type.INCOME ? 0 : 1;
                pair[i] = pair[i].add(p.amount());
            }
        }
        List<MonthCashflow> rows = byMonth.entrySet().stream().map(e -> {
            BigDecimal income = e.getValue()[0];
            BigDecimal expense = e.getValue()[1];
            return new MonthCashflow(e.getKey().toString(), Money.of(income), Money.of(expense),
                    Money.of(income.subtract(expense)), savingsRate(income, expense));
        }).toList();
        BigDecimal ti = rows.stream().map(MonthCashflow::income).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal te = rows.stream().map(MonthCashflow::expense).reduce(Money.ZERO, BigDecimal::add);
        return new CashflowReport(rows, ti, te, savingsRate(ti, te));
    }

    // ---------- helpers ----------

    static BigDecimal savingsRate(BigDecimal income, BigDecimal expense) {
        if (income.signum() == 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return income.subtract(expense).multiply(BigDecimal.valueOf(100)).divide(income, 1, RoundingMode.HALF_UP);
    }

    static BigDecimal changePercent(BigDecimal now, BigDecimal before) {
        if (before.signum() == 0) {
            return null;
        }
        return now.subtract(before).multiply(BigDecimal.valueOf(100)).divide(before, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal budgetLine(UUID userId, Granularity granularity) {
        return budgets.list(userId).stream()
                .filter(b -> b.active() && b.categoryId() == null && b.period() == Budget.Period.MONTHLY)
                .findFirst()
                .map(b -> granularity == Granularity.MONTH ? b.amount()
                        : b.amount().divide(BigDecimal.valueOf(YearMonth.from(clock.today()).lengthOfMonth()), 2,
                        RoundingMode.HALF_UP))
                .orElse(null);
    }

    private Map<UUID, BigDecimal> topTotals(UUID userId, Map<UUID, Category> all, YearMonth month) {
        Map<UUID, BigDecimal> totals = new HashMap<>();
        for (TxPoint p : expenses(userId, month.atDay(1), month.atEndOfMonth())) {
            totals.merge(CategoryService.topLevelId(all, p.categoryId()), p.amount(), BigDecimal::add);
        }
        return totals;
    }

    private List<TxPoint> expenses(UUID userId, LocalDate from, LocalDate to) {
        return queries.points(userId, List.of(Transaction.Type.EXPENSE), clock.startOfDay(from),
                clock.startOfDay(to.plusDays(1)));
    }

    private static BigDecimal sum(Map<UUID, BigDecimal> m) {
        return Money.of(m.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BadRequestException("INVALID_RANGE", "The end date must be after the start date");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new BadRequestException("RANGE_TOO_LARGE", "Choose a range of at most " + MAX_DAYS + " days");
        }
    }
}
