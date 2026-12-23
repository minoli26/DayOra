package com.dayora.timemoney.seed;

import com.dayora.calendar.service.CustomEventService;
import com.dayora.calendar.service.CustomEventService.EventRequest;
import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.finance.transaction.service.WalletService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Calendar load of the demo's busy weeks (E25). The finance seed already spends more in those weeks (late rides,
 * delivered dinners, snacks); this puts the matching evenings of group work and late-night deadline crunches into
 * the calendar, so busyness and spending tell the same story, including the busy week that is still to come.
 * Past busy weeks also get what those evenings cost: dinner delivered during group work, a ride home after a
 * late crunch, printing for the project.
 */
@Component
class TimeMoneySeedContributor implements SeedContributor {

    private final CustomEventService events;
    private final TransactionService transactions;
    private final CategoryService categories;
    private final WalletService wallets;

    TimeMoneySeedContributor(CustomEventService events, TransactionService transactions, CategoryService categories,
                             WalletService wallets) {
        this.events = events;
        this.transactions = transactions;
        this.categories = categories;
        this.wallets = wallets;
    }

    @Override
    public int order() {
        return 71;
    }

    @Override
    public String name() {
        return "busy weeks in the calendar";
    }

    @Override
    public void seed(SeedContext ctx) {
        Map<UUID, Category> cats = categories.all(ctx.userId());
        UUID delivery = category(cats, "Food", "Dinner-out");
        UUID ride = category(cats, "Transport", "Ride-hailing (PickMe / Uber)");
        UUID printing = category(cats, null, "Stationery & Printing");
        UUID wallet = wallets.defaultWallet(ctx.userId()).getId();
        for (LocalDate monday : ctx.busyWeeks()) {
            for (int d = 0; d < 7; d++) {
                LocalDate day = monday.plusDays(d);
                boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
                if (weekend) {
                    add(ctx, "Group project sprint", day, LocalTime.of(9, 0), 7 * 60, "Library group room");
                } else {
                    add(ctx, "Group project work", day, LocalTime.of(18, 0), 4 * 60 + 30, "Online call");
                }
                if (d == 1 || d == 3) {
                    add(ctx, "Deadline crunch", day, LocalTime.of(22, 30), 150, null);
                }
                if (!day.isBefore(ctx.today())) {
                    continue; // the future busy week has no expenses yet
                }
                if (!weekend && ctx.chance(0.7)) {
                    spend(ctx, wallet, delivery, day, LocalTime.of(20, 30), ctx.between(900, 1800, 50),
                            "Dinner delivered during group work", Transaction.PaymentMethod.EWALLET);
                }
                if (d == 1 || d == 3) {
                    spend(ctx, wallet, ride, day.plusDays(1), LocalTime.of(1, 5), ctx.between(700, 1200, 50),
                            "PickMe ride home after the crunch", Transaction.PaymentMethod.EWALLET);
                }
                if (d == 4) {
                    spend(ctx, wallet, printing, day, LocalTime.of(12, 0), ctx.between(600, 1500, 50),
                            "Project report printing and binding", Transaction.PaymentMethod.CASH);
                }
            }
        }
    }

    private void spend(SeedContext ctx, UUID wallet, UUID category, LocalDate day, LocalTime time, int amount,
                       String note, Transaction.PaymentMethod method) {
        if (category == null) {
            return;
        }
        transactions.create(ctx.userId(), new TransactionRequest(Transaction.Type.EXPENSE, BigDecimal.valueOf(amount),
                wallet, null, category, method, null, day.atTime(time).atZone(ctx.zone()).toInstant(), note, null));
    }

    /** A category by name and the name of its parent (null for a top-level category); null when missing. */
    private static UUID category(Map<UUID, Category> cats, String parent, String name) {
        return cats.values().stream().filter(c -> c.getName().equals(name))
                .filter(c -> parent == null ? c.getParentId() == null
                        : c.getParentId() != null && cats.containsKey(c.getParentId())
                        && cats.get(c.getParentId()).getName().equals(parent))
                .map(Category::getId).findFirst().orElse(null);
    }

    private void add(SeedContext ctx, String title, LocalDate day, LocalTime start, int minutes, String location) {
        Instant s = day.atTime(start).atZone(ctx.zone()).toInstant();
        events.create(ctx.userId(), new EventRequest(title, "Busy week (demo data)", location, s,
                s.plusSeconds(minutes * 60L), false, com.dayora.calendar.model.Category.STUDY, "#e11d48", null, false));
    }
}
