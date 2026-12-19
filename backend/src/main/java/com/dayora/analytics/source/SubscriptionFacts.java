package com.dayora.analytics.source;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.analytics.math.Subscriptions;
import com.dayora.analytics.math.Subscriptions.Found;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringDto;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.insight.rule.FactSource;
import com.dayora.insight.rule.Trigger;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** E23-04: monthly payments that are not tracked as a recurring payment yet. */
@Component
public class SubscriptionFacts implements FactSource {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private final SpendingHistory history;
    private final RecurringService recurring;
    private final AppClock clock;

    public SubscriptionFacts(SpendingHistory history, RecurringService recurring, AppClock clock) {
        this.history = history;
        this.recurring = recurring;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "SUBSCRIPTION";
    }

    @Override
    public Set<Trigger> triggers() {
        return Set.of(Trigger.ANALYTICS);
    }

    @Override
    public List<Fact> facts(UUID userId, Map<String, Object> params) {
        return facts(history.last(userId, Params.whole(params, "historyDays", 200)), recurring.list(userId), clock.today());
    }

    static List<Fact> facts(List<Expense> expenses, List<RecurringDto> tracked, LocalDate today) {
        return Subscriptions.find(expenses, today).stream()
                .filter(f -> tracked.stream().noneMatch(r -> same(r, f)))
                .map(SubscriptionFacts::fact).toList();
    }

    private static boolean same(RecurringDto r, Found f) {
        return Subscriptions.normalise(r.name()).equals(Subscriptions.normalise(f.merchant()))
                && Subscriptions.sameAmount(r.amount(), f.last().amount());
    }

    private static Fact fact(Found f) {
        Expense last = f.last();
        Map<String, Object> v = new HashMap<>();
        v.put("name", f.merchant());
        v.put("amount", last.amount());
        v.put("count", f.payments().size());
        v.put("category", last.category());
        v.put("categoryId", last.categoryId().toString());
        v.put("walletId", last.walletId().toString());
        v.put("lastPaid", last.date());
        v.put("paidOn", f.payments().stream().map(p -> DAY.format(p.date())).collect(Collectors.joining(", ")));
        return new Fact(Subscriptions.normalise(f.merchant()) + ":" + last.amount().toBigInteger(), v);
    }
}
