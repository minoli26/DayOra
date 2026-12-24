package com.dayora.finance.budget.service;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.domain.UserProfile;
import com.dayora.common.domain.Money;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetDto;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetRequest;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetUpdateRequest;
import com.dayora.finance.budget.dto.BudgetDtos.SuggestionDto;
import com.dayora.finance.budget.repository.BudgetAlertRepository;
import com.dayora.finance.budget.repository.BudgetRepository;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionQueries;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Budgets, progress, threshold alerts, rollover and suggestions (E03-01 .. E03-05). */
@Service
public class BudgetService {

    private final BudgetRepository budgets;
    private final BudgetAlertRepository alerts;
    private final CategoryService categories;
    private final TransactionQueries queries;
    private final NotificationService notifications;
    private final UserDirectory userDirectory;
    private final AppClock clock;

    public BudgetService(BudgetRepository budgets, BudgetAlertRepository alerts, CategoryService categories,
                         TransactionQueries queries, NotificationService notifications, UserDirectory userDirectory,
                         AppClock clock) {
        this.budgets = budgets;
        this.alerts = alerts;
        this.categories = categories;
        this.queries = queries;
        this.notifications = notifications;
        this.userDirectory = userDirectory;
        this.clock = clock;
    }

    @Transactional
    public BudgetDto create(UUID userId, BudgetRequest req) {
        if (req.categoryId() != null) {
            categories.get(userId, req.categoryId());
        }
        Budget b = new Budget();
        b.setUserId(userId);
        b.setCategoryId(req.categoryId());
        b.setPeriod(req.period());
        b.setAmount(req.amount());
        b.setRollover(req.rollover());
        try {
            budgets.saveAndFlush(b);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("BUDGET_EXISTS",
                    "There is already an active " + req.period().name().toLowerCase() + " budget for this category");
        }
        // a budget created mid-period may already be past a threshold - alert straight away
        evaluateAlerts(userId);
        return toDto(userId, b, categories.all(userId));
    }

    @Transactional(readOnly = true)
    public List<BudgetDto> list(UUID userId) {
        Map<UUID, Category> cats = categories.all(userId);
        return budgets.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(b -> toDto(userId, b, cats))
                .sorted(Comparator.comparing(BudgetDto::active).reversed()
                        .thenComparing(BudgetDto::percentUsed, Comparator.reverseOrder()))
                .toList();
    }

    /** Money used of one budget, from the start of its week or month to a day. */
    public record Usage(String name, BigDecimal limit, BigDecimal spent) {
    }

    /** The active budgets as they stood at the end of a day, for the Life Balance Score (E26-01). */
    @Transactional(readOnly = true)
    public List<Usage> usageOn(UUID userId, LocalDate day) {
        Map<UUID, Category> cats = categories.all(userId);
        return budgets.findByUserIdAndActiveTrue(userId).stream().map(b -> {
            LocalDate start = BudgetMath.window(b.getPeriod(), day).start();
            BudgetMath.Progress p = progress(userId, b, new BudgetMath.Window(start, day.plusDays(1)));
            Category c = b.getCategoryId() == null ? null : cats.get(b.getCategoryId());
            return new Usage(c == null ? "Overall" : c.getName(), p.available(), p.spent());
        }).toList();
    }

    @Transactional
    public BudgetDto update(UUID userId, UUID id, BudgetUpdateRequest req) {
        Budget b = get(userId, id);
        if (req.amount() != null) b.setAmount(req.amount());
        if (req.rollover() != null) b.setRollover(req.rollover());
        if (req.active() != null) b.setActive(req.active());
        try {
            budgets.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("BUDGET_EXISTS", "There is already an active budget for this category");
        }
        // lowering the amount can cross a threshold without any new expense
        evaluateAlerts(userId);
        return toDto(userId, b, categories.all(userId));
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        budgets.delete(get(userId, id));
    }

    /**
     * Sends at most one alert per threshold (50 / 80 / 100 %) per budget period (E03-03).
     * Called after every committed expense change.
     */
    @Transactional
    public int evaluateAlerts(UUID userId) {
        boolean enabled = userDirectory.profile(userId).map(UserProfile::isNotifyBudgetAlerts).orElse(true);
        Map<UUID, Category> cats = categories.all(userId);
        int sent = 0;
        for (Budget b : budgets.findByUserIdAndActiveTrue(userId)) {
            BudgetMath.Window w = BudgetMath.window(b.getPeriod(), clock.today());
            BudgetMath.Progress p = progress(userId, b, w);
            for (int threshold : BudgetMath.reachedThresholds(p.percentUsed())) {
                if (alerts.recordIfAbsent(userId, b.getId(), w.start(), (short) threshold) == 0) {
                    continue;
                }
                if (enabled) {
                    notifyThreshold(userId, b, cats, p, threshold);
                }
                sent++;
            }
        }
        return sent;
    }

    /** One suggestion per top-level category with spending in the last 3 full months, plus overall. */
    @Transactional(readOnly = true)
    public List<SuggestionDto> suggestions(UUID userId) {
        LocalDate thisMonth = clock.today().withDayOfMonth(1);
        List<LocalDate> months = List.of(thisMonth.minusMonths(3), thisMonth.minusMonths(2), thisMonth.minusMonths(1));
        List<SuggestionDto> result = new ArrayList<>();
        for (Category c : categories.topLevel(userId)) {
            if (c.isHidden()) {
                continue;
            }
            Set<UUID> ids = categories.descendantIds(userId, c.getId());
            suggestionFor(userId, months, ids, c).ifPresent(result::add);
        }
        result.sort(Comparator.comparing(SuggestionDto::suggestedMonthly).reversed());
        suggestionFor(userId, months, null, null).ifPresent(s -> result.add(0, s));
        return result;
    }

    private java.util.Optional<SuggestionDto> suggestionFor(UUID userId, List<LocalDate> months, Set<UUID> ids,
                                                            Category c) {
        List<BigDecimal> totals = months.stream()
                .map(m -> queries.sumExpenses(userId, ids, clock.startOfDay(m), clock.startOfDay(m.plusMonths(1))))
                .toList();
        if (totals.stream().allMatch(t -> t.signum() == 0)) {
            return java.util.Optional.empty();
        }
        BudgetSuggester.Suggestion s = BudgetSuggester.suggest(totals);
        return java.util.Optional.of(new SuggestionDto(c == null ? null : c.getId(),
                c == null ? "Overall" : c.getName(), c == null ? "wallet" : c.getIcon(),
                c == null ? "#0f766e" : c.getColor(), totals, s.average(), s.trendPerMonth(), s.monthly(),
                s.weekly(), s.explanation()));
    }

    private void notifyThreshold(UUID userId, Budget b, Map<UUID, Category> cats, BudgetMath.Progress p,
                                 int threshold) {
        String name = b.getCategoryId() == null ? "Overall" : cats.get(b.getCategoryId()).getName();
        String period = b.getPeriod() == Budget.Period.WEEKLY ? "weekly" : "monthly";
        Notification.Severity severity = threshold >= 100 ? Notification.Severity.CRITICAL
                : threshold >= 80 ? Notification.Severity.WARNING : Notification.Severity.INFO;
        String title = threshold >= 100 ? name + " budget exceeded" : name + " budget " + threshold + "% used";
        String message = "You have spent " + Money.rs(p.spent()) + " of your " + period + " "
                + name + " budget of " + Money.rs(p.available()) + " ("
                + p.percentUsed().stripTrailingZeros().toPlainString() + "%). "
                + (p.remaining().signum() > 0 ? Money.rs(p.remaining()) + " left."
                : "You are " + Money.rs(p.remaining().negate()) + " over.");
        notifications.notify(userId, "BUDGET_ALERT", severity, title, message, "/budgets");
    }

    private Budget get(UUID userId, UUID id) {
        return budgets.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Budget"));
    }

    private Set<UUID> categoryIds(UUID userId, Budget b) {
        return b.getCategoryId() == null ? null : categories.descendantIds(userId, b.getCategoryId());
    }

    private BudgetMath.Progress progress(UUID userId, Budget b, BudgetMath.Window w) {
        Set<UUID> ids = categoryIds(userId, b);
        BigDecimal spent = queries.sumExpenses(userId, ids, clock.startOfDay(w.start()),
                clock.startOfDay(w.endExclusive()));
        BigDecimal carried = BigDecimal.ZERO;
        if (b.isRollover()) {
            BudgetMath.Window prev = BudgetMath.previous(b.getPeriod(), w);
            BigDecimal prevSpent = queries.sumExpenses(userId, ids, clock.startOfDay(prev.start()),
                    clock.startOfDay(prev.endExclusive()));
            carried = BudgetMath.carried(true, b.getAmount(), prevSpent);
        }
        return BudgetMath.progress(b.getAmount(), carried, spent);
    }

    private BudgetDto toDto(UUID userId, Budget b, Map<UUID, Category> cats) {
        BudgetMath.Window w = BudgetMath.window(b.getPeriod(), clock.today());
        BudgetMath.Progress p = progress(userId, b, w);
        Category c = b.getCategoryId() == null ? null : cats.get(b.getCategoryId());
        List<Integer> sent = alerts.findByBudgetIdAndPeriodStart(b.getId(), w.start()).stream()
                .map(a -> (int) a.getThreshold()).sorted().toList();
        return new BudgetDto(b.getId(), b.getCategoryId(), c == null ? "Overall" : c.getName(),
                c == null ? "wallet" : c.getIcon(), c == null ? "#0f766e" : c.getColor(), b.getPeriod(),
                b.getAmount(), b.isRollover(), b.isActive(), w.start(), w.endInclusive(),
                p.available().subtract(b.getAmount()), p.available(), p.spent(), p.remaining(), p.percentUsed(),
                p.status(), sent);
    }
}
