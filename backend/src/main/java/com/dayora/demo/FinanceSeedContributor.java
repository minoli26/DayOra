package com.dayora.demo;

import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetRequest;
import com.dayora.finance.budget.service.BudgetService;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringRequest;
import com.dayora.finance.recurring.service.RecurringService;
import com.dayora.finance.savings.service.SavingsService;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.repository.CategoryRepository;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.finance.transaction.service.WalletService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Four months of student spending (E00-11): daily meals and bus fares on weekdays, eating out and outings at
 * weekends, more snacks / printing / ride-hailing and fewer outings in exam weeks, a monthly allowance, part-time
 * pay, a recurring boarding fee, budgets and a savings goal.
 */
@Component
public class FinanceSeedContributor implements SeedContributor {

    private final CategoryRepository categories;
    private final TransactionRepository transactions;
    private final WalletService wallets;
    private final RecurringService recurring;
    private final BudgetService budgets;
    private final SavingsService savings;

    public FinanceSeedContributor(CategoryRepository categories, TransactionRepository transactions,
                                  WalletService wallets, RecurringService recurring, BudgetService budgets,
                                  SavingsService savings) {
        this.categories = categories;
        this.transactions = transactions;
        this.wallets = wallets;
        this.recurring = recurring;
        this.budgets = budgets;
        this.savings = savings;
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public String name() {
        return "finance";
    }

    @Override
    public void seed(SeedContext ctx) {
        Map<String, UUID> cat = categoryIndex(ctx.userId());
        UUID wallet = wallets.defaultWallet(ctx.userId()).getId();
        List<Transaction> rows = new ArrayList<>();
        Spend spend = (day, time, amount, category, note, method) ->
                rows.add(tx(ctx, wallet, Transaction.Type.EXPENSE, day, time, amount, cat.get(category), note, method));

        for (LocalDate day = ctx.historyStart(); !day.isAfter(ctx.today()); day = day.plusDays(1)) {
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            boolean busy = ctx.isBusy(day);

            if (day.equals(ctx.historyStart())) {
                // money brought into the semester, so the demo wallet starts (and stays) above zero
                rows.add(tx(ctx, wallet, Transaction.Type.INCOME, day, LocalTime.of(8, 0), 75000, null,
                        "Savings from last semester", Transaction.PaymentMethod.BANK_TRANSFER, Transaction.IncomeType.OTHER));
            }
            if (day.getDayOfMonth() == 1) {
                rows.add(tx(ctx, wallet, Transaction.Type.INCOME, day, LocalTime.of(9, 0), 40000, null,
                        "Monthly allowance", Transaction.PaymentMethod.BANK_TRANSFER, Transaction.IncomeType.ALLOWANCE));
                spend.add(day, LocalTime.of(10, 0), 1499, "Mobile & Internet", "Data package",
                        Transaction.PaymentMethod.EWALLET);
            }
            if (day.getDayOfMonth() == 25) {
                rows.add(tx(ctx, wallet, Transaction.Type.INCOME, day, LocalTime.of(18, 0), ctx.between(15000, 22000, 500),
                        null, "Tutoring (part-time)", Transaction.PaymentMethod.BANK_TRANSFER,
                        Transaction.IncomeType.PART_TIME));
            }
            if (day.getDayOfMonth() == 10) {
                spend.add(day, LocalTime.of(17, 0), ctx.between(900, 1600, 50), "Boarding / Rent/Electricity",
                        "Electricity share", Transaction.PaymentMethod.CASH);
            }

            spend.add(day, LocalTime.of(7, 30), ctx.between(120, 250, 10), "Food/Breakfast", "Breakfast",
                    Transaction.PaymentMethod.CASH);
            if (weekend) {
                if (ctx.chance(busy ? 0.2 : 0.6)) {
                    spend.add(day, LocalTime.of(13, 0), ctx.between(900, 2200, 50), "Food/Lunch-out", "Lunch with friends",
                            Transaction.PaymentMethod.CARD);
                } else {
                    spend.add(day, LocalTime.of(12, 30), ctx.between(250, 400, 10), "Food/Lunch", "Lunch",
                            Transaction.PaymentMethod.CASH);
                }
                if (!busy && ctx.chance(0.45)) {
                    spend.add(day, LocalTime.of(16, 0), ctx.between(800, 2500, 100), "Entertainment", "Movie / outing",
                            Transaction.PaymentMethod.CARD);
                }
                if (ctx.chance(0.3)) {
                    spend.add(day, LocalTime.of(19, 30), ctx.between(450, 1200, 50), "Transport/Ride-hailing (PickMe / Uber)",
                            "PickMe ride", Transaction.PaymentMethod.EWALLET);
                }
                if (ctx.chance(0.25)) {
                    spend.add(day, LocalTime.of(11, 0), ctx.between(1200, 4500, 100), "Shopping", "Groceries and essentials",
                            Transaction.PaymentMethod.CARD);
                }
            } else {
                spend.add(day, LocalTime.of(7, 45), ctx.between(40, 70, 5), "Transport/Bus", "Bus to campus",
                        Transaction.PaymentMethod.CASH);
                spend.add(day, LocalTime.of(17, 30), ctx.between(40, 70, 5), "Transport/Bus", "Bus home",
                        Transaction.PaymentMethod.CASH);
                spend.add(day, LocalTime.of(12, 30), ctx.between(250, 450, 10), "Food/Lunch", "Canteen lunch",
                        Transaction.PaymentMethod.CASH);
                if (ctx.chance(busy ? 0.9 : 0.5)) {
                    spend.add(day, LocalTime.of(15, 30), ctx.between(80, busy ? 350 : 200, 10), "Food/Tea time & snacks",
                            busy ? "Coffee and snacks (study)" : "Tea and snacks", Transaction.PaymentMethod.CASH);
                }
                if (ctx.chance(busy ? 0.6 : 0.12)) {
                    spend.add(day, LocalTime.of(10, 30), ctx.between(50, 600, 10), "Stationery & Printing",
                            "Printing notes", Transaction.PaymentMethod.CASH);
                }
                if (busy && ctx.chance(0.35)) {
                    spend.add(day, LocalTime.of(22, 0), ctx.between(500, 900, 50), "Transport/Ride-hailing (PickMe / Uber)",
                            "Late ride after study group", Transaction.PaymentMethod.EWALLET);
                }
            }
            if (ctx.chance(busy ? 0.45 : 0.15)) {
                spend.add(day, LocalTime.of(20, 0), ctx.between(700, 1500, 50), "Food/Dinner-out", "Dinner delivery",
                        Transaction.PaymentMethod.EWALLET);
            } else {
                spend.add(day, LocalTime.of(20, 0), ctx.between(200, 350, 10), "Food/Dinner", "Dinner",
                        Transaction.PaymentMethod.CASH);
            }
            if (ctx.chance(0.04)) {
                spend.add(day, LocalTime.of(18, 0), ctx.between(300, 1500, 50), "Health", "Pharmacy",
                        Transaction.PaymentMethod.CASH);
            }
            if (ctx.chance(0.05)) {
                spend.add(day, LocalTime.of(18, 30), ctx.between(400, 2000, 100), "Personal Care & Cosmetics",
                        "Toiletries", Transaction.PaymentMethod.CARD);
            }
        }
        transactions.saveAll(rows);

        LocalDate start = ctx.historyStart();
        recurring.create(ctx.userId(), new RecurringRequest("Boarding fee", RecurringItem.Direction.EXPENSE,
                new BigDecimal("12000"), RecurringItem.AmountType.FIXED, cat.get("Boarding / Rent/Rent"), null, wallet,
                RecurringItem.Frequency.MONTHLY, 5, null, start, null, "3,1", true));
        recurring.create(ctx.userId(), new RecurringRequest("Monthly allowance", RecurringItem.Direction.INCOME,
                new BigDecimal("40000"), RecurringItem.AmountType.FIXED, null, Transaction.IncomeType.ALLOWANCE, wallet,
                RecurringItem.Frequency.MONTHLY, 1, null, ctx.today().plusDays(1), null, "1", true));

        budgets.create(ctx.userId(), new BudgetRequest(null, Budget.Period.MONTHLY, new BigDecimal("62000"), false));
        budgets.create(ctx.userId(), new BudgetRequest(cat.get("Food"), Budget.Period.MONTHLY, new BigDecimal("32000"), true));
        budgets.create(ctx.userId(), new BudgetRequest(cat.get("Transport"), Budget.Period.MONTHLY, new BigDecimal("7500"), false));
        budgets.create(ctx.userId(), new BudgetRequest(cat.get("Entertainment"), Budget.Period.WEEKLY, new BigDecimal("2500"), false));

        SavingsService.GoalDto goal = savings.create(ctx.userId(), new SavingsService.GoalRequest("Laptop fund",
                new BigDecimal("180000"), ctx.today().plusMonths(8)));
        savings.contribute(ctx.userId(), goal.id(), new SavingsService.ContributionRequest(
                SavingsService.ContributionRequest.Kind.CONTRIBUTE, new BigDecimal("15000"), "Saved from allowance",
                ctx.today().minusDays(20)));
        savings.contribute(ctx.userId(), goal.id(), new SavingsService.ContributionRequest(
                SavingsService.ContributionRequest.Kind.CONTRIBUTE, new BigDecimal("8000"), "Tutoring money",
                ctx.today().minusDays(2)));
    }

    @FunctionalInterface
    private interface Spend {
        void add(LocalDate day, LocalTime time, int amount, String category, String note,
                 Transaction.PaymentMethod method);
    }

    private static Transaction tx(SeedContext ctx, UUID wallet, Transaction.Type type, LocalDate day, LocalTime time,
                                  int amount, UUID categoryId, String note, Transaction.PaymentMethod method) {
        return tx(ctx, wallet, type, day, time, amount, categoryId, note, method, null);
    }

    private static Transaction tx(SeedContext ctx, UUID wallet, Transaction.Type type, LocalDate day, LocalTime time,
                                  int amount, UUID categoryId, String note, Transaction.PaymentMethod method,
                                  Transaction.IncomeType incomeType) {
        Transaction t = new Transaction();
        t.setUserId(ctx.userId());
        t.setType(type);
        t.setAmount(BigDecimal.valueOf(amount).setScale(2));
        t.setWalletId(wallet);
        t.setCategoryId(categoryId);
        t.setPaymentMethod(method);
        t.setIncomeType(incomeType);
        t.setOccurredAt(day.atTime(time).atZone(ctx.zone()).toInstant());
        t.setNote(note);
        return t;
    }

    /** Category ids by "Parent" or "Parent/Child" name. */
    private Map<String, UUID> categoryIndex(UUID userId) {
        List<Category> all = categories.findByUserIdOrderBySortOrderAscNameAsc(userId);
        Map<UUID, String> names = new HashMap<>();
        all.forEach(c -> names.put(c.getId(), c.getName()));
        Map<String, UUID> index = new HashMap<>();
        for (Category c : all) {
            String key = c.getParentId() == null ? c.getName() : names.get(c.getParentId()) + "/" + c.getName();
            index.put(key, c.getId());
        }
        return index;
    }
}
