package com.dayora.assistant.tools;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.assistant.afford.AffordabilityService;
import com.dayora.calendar.model.CalendarItem;
import com.dayora.calendar.model.SourceType;
import com.dayora.calendar.service.CalendarService;
import com.dayora.cashflow.CashFlowService;
import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.service.CategoryService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * E27-03 what the assistant may look at and do. Every method works for one user only: the user id is bound when the
 * tools are created for a request ({@link UserTools}), so the model can never ask about anybody else. Results are
 * summaries (totals, counts, titles), never raw records, notes or account details (E27-05). Changes are only proposed;
 * they are written when the user confirms them.
 */
@Component
public class AssistantToolbox {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final Set<SourceType> DEADLINES = EnumSet.of(SourceType.ASSIGNMENT,
            SourceType.EXAM, SourceType.WORK_TASK, SourceType.PERSONAL_TASK,
            SourceType.BILL);

    final SpendingHistory spending;
    final CashFlowService cashFlow;
    final AffordabilityService affordability;
    final CalendarService calendar;
    final CategoryService categories;
    final JdbcTemplate jdbc;
    final AppClock clock;

    public AssistantToolbox(SpendingHistory spending, CashFlowService cashFlow, AffordabilityService affordability,
                            CalendarService calendar, CategoryService categories, JdbcTemplate jdbc, AppClock clock) {
        this.spending = spending;
        this.cashFlow = cashFlow;
        this.affordability = affordability;
        this.calendar = calendar;
        this.categories = categories;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public UserTools forUser(UUID userId) {
        return new UserTools(this, userId);
    }

    // ------------------------------------------------------------------ the data behind the tools

    public String spendingSummary(UUID userId, int days) {
        int d = Math.max(1, Math.min(90, days));
        List<Expense> list = spending.last(userId, d);
        BigDecimal total = list.stream().map(Expense::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, BigDecimal> byTop = list.stream().collect(Collectors.groupingBy(
                e -> e.topCategory() == null ? "Other" : e.topCategory(), Collectors.reducing(BigDecimal.ZERO,
                        Expense::amount, BigDecimal::add)));
        String top = byTop.entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .limit(6).map(e -> e.getKey() + " " + Money.rs(e.getValue())).collect(Collectors.joining(", "));
        return "Spending in the last " + d + (d == 1 ? " day" : " days") + ": " + Money.rs(total) + " in " + list.size()
                + " expenses." + (top.isEmpty() ? "" : " By category: " + top + ".");
    }

    public String safeToSpend(UUID userId) {
        var s = cashFlow.overview(userId).safeToSpend();
        String until = " until the next income on " + DAY.format(s.nextIncome()) + (s.assumed() ? " (assumed date)" : "");
        String after = " after bills " + Money.rs(s.fixedPayments()) + ", savings " + Money.rs(s.savings())
                + " and a buffer of " + Money.rs(s.buffer());
        if (s.available() == null || s.available().signum() <= 0) {
            return "Safe to spend: nothing" + until + ". The money is " + Money.rs(s.shortfall()) + " short" + after
                    + ". Spent today " + Money.rs(s.spentToday()) + ".";
        }
        return "Safe to spend: " + Money.rs(s.perDay()) + " a day for " + s.days() + (s.days() == 1 ? " day" : " days")
                + until + ". Free in total " + Money.rs(s.available()) + after + ". Spent today "
                + Money.rs(s.spentToday()) + ".";
    }

    public String freeTime(UUID userId, LocalDate from, int days, int minMinutes) {
        LocalDate start = from == null || from.isBefore(clock.today()) ? clock.today() : from;
        int d = Math.max(1, Math.min(7, days));
        int min = Math.max(15, Math.min(480, minMinutes));
        ZoneId zone = clock.zone();
        var slots = calendar.freeIntervals(userId, start, start.plusDays(d - 1L), Duration.ofMinutes(min),
                Duration.ofMinutes(10));
        if (slots.isEmpty()) {
            return "No free time of " + min + " minutes or more between " + DAY.format(start) + " and " + DAY.format(start.plusDays(d - 1L)) + ".";
        }
        return "Free time (at least " + min + " min): " + slots.stream().limit(12)
                .map(i -> WHEN.format(i.start().atZone(zone)) + "–" + i.end().atZone(zone).toLocalTime()
                        + " (" + Duration.between(i.start(), i.end()).toMinutes() + " min)")
                .collect(Collectors.joining("; ")) + ".";
    }

    public String deadlines(UUID userId, int days) {
        int d = Math.max(1, Math.min(30, days));
        List<CalendarItem> items = calendar.events(userId, clock.today(), clock.today().plusDays(d), false).stream()
                .filter(i -> DEADLINES.contains(i.sourceType()) && i.start().isAfter(clock.now()))
                .sorted(Comparator.comparing(CalendarItem::start)).limit(15).toList();
        if (items.isEmpty()) {
            return "Nothing due in the next " + d + " days.";
        }
        return "Due in the next " + d + " days: " + items.stream()
                .map(i -> kind(i.sourceType()) + " \"" + i.title() + "\" " + WHEN.format(i.start().atZone(clock.zone())))
                .collect(Collectors.joining("; ")) + ".";
    }

    private static String kind(SourceType t) {
        return switch (t) {
            case ASSIGNMENT -> "assignment";
            case EXAM -> "exam";
            case WORK_TASK -> "work task";
            case BILL -> "bill";
            default -> "task";
        };
    }

    /**
     * The expense sub-category best matching a name the model or the user gave. Expenses need a leaf category, so a
     * parent match ("Food") becomes its first sub-category; with no match at all, a sub-category called "Other".
     */
    public Category category(UUID userId, String name) {
        List<Category> all = new ArrayList<>(categories.all(userId).values());
        all.sort(Comparator.comparingInt(Category::getSortOrder));
        Set<UUID> parents = all.stream().map(Category::getParentId).filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        List<Category> leaves = all.stream().filter(c -> !parents.contains(c.getId()) && !c.isHidden()).toList();
        if (name != null && !name.isBlank()) {
            String n = name.strip().toLowerCase(Locale.ROOT);
            Map<Integer, Category> ranked = new LinkedHashMap<>();
            for (Category c : all) {
                if (c.isHidden()) {
                    continue;
                }
                String cn = c.getName().toLowerCase(Locale.ROOT);
                int rank = cn.equals(n) ? 0 : cn.startsWith(n) || n.startsWith(cn) ? 1
                        : n.contains(cn) || cn.contains(n) ? 2 : -1;
                if (rank >= 0) {
                    ranked.putIfAbsent(rank, c);
                }
            }
            Category best = ranked.entrySet().stream().min(Map.Entry.comparingByKey()).map(Map.Entry::getValue)
                    .orElse(null);
            if (best != null) {
                return parents.contains(best.getId())
                        ? leaves.stream().filter(c -> best.getId().equals(c.getParentId())).findFirst().orElse(null)
                        : best;
            }
        }
        return leaves.stream().filter(c -> c.getName().toLowerCase(Locale.ROOT).contains("other")).findFirst()
                .orElse(leaves.isEmpty() ? null : leaves.get(0));
    }
}
