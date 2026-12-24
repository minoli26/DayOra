package com.dayora.finance.recurring.service;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.domain.UserProfile;
import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.recurring.domain.BillInstance;
import com.dayora.finance.recurring.domain.RecurringItem;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.dto.RecurringDtos.CalendarEventDto;
import com.dayora.finance.recurring.dto.RecurringDtos.NextIncomeDto;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringDto;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringRequest;
import com.dayora.finance.recurring.dto.RecurringDtos.SettleRequest;
import com.dayora.finance.recurring.dto.RecurringDtos.UpcomingDto;
import com.dayora.finance.recurring.repository.BillInstanceRepository;
import com.dayora.finance.recurring.repository.RecurringItemRepository;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.event.TransactionDeletingEvent;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Recurring payments, generated bills, reminders and recurring income (E04-01 .. E04-05). */
@Service
public class RecurringService {

    /** How far ahead bills are generated. */
    static final int HORIZON_DAYS = 60;

    private final RecurringItemRepository items;
    private final BillInstanceRepository bills;
    private final CategoryService categories;
    private final TransactionService transactions;
    private final NotificationService notifications;
    private final UserDirectory userDirectory;
    private final AppClock clock;

    public RecurringService(RecurringItemRepository items, BillInstanceRepository bills, CategoryService categories,
                            TransactionService transactions, NotificationService notifications,
                            UserDirectory userDirectory, AppClock clock) {
        this.items = items;
        this.bills = bills;
        this.categories = categories;
        this.transactions = transactions;
        this.notifications = notifications;
        this.userDirectory = userDirectory;
        this.clock = clock;
    }

    // ---------- recurring items ----------

    @Transactional(readOnly = true)
    public List<RecurringDto> list(UUID userId) {
        Map<UUID, Category> cats = categories.all(userId);
        return items.findByUserIdOrderByNameAsc(userId).stream().map(i -> toDto(i, cats)).toList();
    }

    @Transactional
    public RecurringDto create(UUID userId, RecurringRequest req) {
        RecurringItem item = new RecurringItem();
        item.setUserId(userId);
        apply(userId, item, req);
        items.save(item);
        generate(item, clock.today());
        return toDto(item, categories.all(userId));
    }

    @Transactional
    public RecurringDto update(UUID userId, UUID id, RecurringRequest req) {
        RecurringItem item = get(userId, id);
        RecurringItem.Frequency before = item.getFrequency();
        apply(userId, item, req);
        reschedule(item, clock.today(), before == item.getFrequency());
        return toDto(item, categories.all(userId));
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        items.delete(get(userId, id));
    }

    // ---------- bills (E04-02) ----------

    /**
     * Applies an edited schedule to the open bills. A bill keeps its row, and with it any money
     * reserved for it, as long as its week, month or year still has a due date; only its date and amount change.
     */
    private void reschedule(RecurringItem item, LocalDate today, boolean samePeriods) {
        Map<String, BillInstance> open = new LinkedHashMap<>();
        List<BillInstance> obsolete = new ArrayList<>();
        for (BillInstance b : bills.findByRecurringIdAndStatusOrderByDueDateAsc(item.getId(),
                BillInstance.Status.PENDING)) {
            if (open.putIfAbsent(Recurrence.period(item.getFrequency(), b.getDueDate()), b) != null) {
                obsolete.add(b);
            }
        }
        List<LocalDate> dates = item.isActive()
                ? Recurrence.occurrences(item, today, today.plusDays(HORIZON_DAYS)) : List.of();
        Map<BillInstance, LocalDate> kept = new LinkedHashMap<>();
        for (LocalDate due : dates) {
            BillInstance b = open.remove(Recurrence.period(item.getFrequency(), due));
            if (b != null) {
                kept.put(b, due);
            }
        }
        obsolete.addAll(open.values());
        obsolete.removeIf(b -> b.getDueDate().isBefore(today)); // overdue bills still have to be paid
        bills.deleteAll(obsolete);
        bills.flush();
        kept.forEach((bill, due) -> {
            bill.setAmount(item.getAmount());
            if (!due.equals(bill.getDueDate())) {
                bill.setDueDate(due);
                bills.forgetReminders(bill.getId());
            }
        });
        bills.flush();
        if (samePeriods) {
            generate(item, today);
        } else {
            // a new rhythm starts now: an old weekly bill says nothing about this month's new monthly one
            dates.forEach(due -> bills.insertIfAbsent(item.getUserId(), item.getId(), due, item.getAmount()));
        }
    }

    /**
     * Creates bill instances from today until the horizon. Idempotent, and at most one per week, month or year: when
     * the due day moves after this month's bill was paid, the next bill is next month's.
     */
    @Transactional
    public int generate(RecurringItem item, LocalDate today) {
        if (!item.isActive()) {
            return 0;
        }
        List<LocalDate> dates = Recurrence.occurrences(item, today, today.plusDays(HORIZON_DAYS));
        if (dates.isEmpty()) {
            return 0;
        }
        Set<String> billed = bills.dueDatesBetween(item.getId(), today.minusYears(1), today.plusYears(1)).stream()
                .map(d -> Recurrence.period(item.getFrequency(), d)).collect(Collectors.toSet());
        int created = 0;
        for (LocalDate due : dates) {
            if (billed.contains(Recurrence.period(item.getFrequency(), due))) {
                continue;
            }
            created += bills.insertIfAbsent(item.getUserId(), item.getId(), due, item.getAmount());
        }
        return created;
    }

    /** Nightly job entry point: generate upcoming bills for every active item. */
    @Transactional
    public int generateAll() {
        LocalDate today = clock.today();
        return items.findByActiveTrue().stream().mapToInt(i -> generate(i, today)).sum();
    }

    /** Marks a bill paid (or an income received) and records the real transaction. */
    @Transactional
    public BillDto settle(UUID userId, UUID billId, SettleRequest req) {
        BillInstance bill = lockBill(userId, billId);
        if (bill.getStatus() != BillInstance.Status.PENDING) {
            throw new ConflictException("BILL_SETTLED", "This bill is already " + bill.getStatus().name().toLowerCase());
        }
        RecurringItem item = get(userId, bill.getRecurringId());
        BigDecimal amount = req != null && req.amount() != null ? req.amount() : bill.getAmount();
        LocalDate date = req != null && req.date() != null ? req.date() : clock.today();
        UUID wallet = req != null && req.walletId() != null ? req.walletId() : item.getWalletId();
        boolean expense = item.getDirection() == RecurringItem.Direction.EXPENSE;
        if (expense && item.getCategoryId() == null) {
            throw new BadRequestException("CATEGORY_REQUIRED", "Set a category on the recurring payment first");
        }
        var tx = transactions.create(userId, new TransactionRequest(
                expense ? Transaction.Type.EXPENSE : Transaction.Type.INCOME, amount, wallet, null,
                expense ? item.getCategoryId() : null, Transaction.PaymentMethod.CASH,
                expense ? null : (item.getIncomeType() == null ? Transaction.IncomeType.OTHER : item.getIncomeType()),
                date.equals(clock.today()) ? clock.now() : clock.startOfDay(date).plusSeconds(12 * 3600),
                item.getName(), null));
        bill.setAmount(Money.of(amount));
        bill.setStatus(BillInstance.Status.PAID);
        bill.setTransactionId(tx.id());
        bill.setSettledAt(clock.now());
        return toBillDto(bill, item, categories.all(userId));
    }

    @Transactional
    public BillDto skip(UUID userId, UUID billId) {
        BillInstance bill = lockBill(userId, billId);
        if (bill.getStatus() != BillInstance.Status.PENDING) {
            throw new ConflictException("BILL_SETTLED", "This bill is already " + bill.getStatus().name().toLowerCase());
        }
        bill.setStatus(BillInstance.Status.SKIPPED);
        bill.setSettledAt(clock.now());
        return toBillDto(bill, get(userId, bill.getRecurringId()), categories.all(userId));
    }

    /** The expense of a paid bill (or a received income) is being deleted: the bill is open again. */
    @EventListener
    @Transactional
    public void onTransactionDeleting(TransactionDeletingEvent event) {
        bills.findByUserIdAndTransactionId(event.userId(), event.transactionId()).ifPresent(bill -> {
            bill.setStatus(BillInstance.Status.PENDING);
            bill.setAmount(get(event.userId(), bill.getRecurringId()).getAmount());
            bill.setTransactionId(null);
            bill.setSettledAt(null);
        });
    }

    /** Next N days (E04-04) plus anything overdue. */
    @Transactional(readOnly = true)
    public UpcomingDto upcoming(UUID userId, int days) {
        LocalDate today = clock.today();
        Map<UUID, RecurringItem> byId = itemsById(userId);
        Map<UUID, Category> cats = categories.all(userId);
        List<BillDto> overdue = bills.findByUserIdAndStatusAndDueDateBeforeOrderByDueDateAsc(userId,
                        BillInstance.Status.PENDING, today).stream()
                .filter(b -> byId.containsKey(b.getRecurringId()))
                .map(b -> toBillDto(b, byId.get(b.getRecurringId()), cats)).toList();
        List<BillDto> upcoming = bills.findByUserIdAndDueDateBetweenOrderByDueDateAsc(userId, today,
                        today.plusDays(days)).stream()
                .filter(b -> b.getStatus() == BillInstance.Status.PENDING)
                .filter(b -> byId.containsKey(b.getRecurringId()))
                .map(b -> toBillDto(b, byId.get(b.getRecurringId()), cats)).toList();
        BigDecimal toPay = upcoming.stream().filter(b -> b.direction() == RecurringItem.Direction.EXPENSE)
                .map(BillDto::amount).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal income = upcoming.stream().filter(b -> b.direction() == RecurringItem.Direction.INCOME)
                .map(BillDto::amount).reduce(Money.ZERO, BigDecimal::add);
        return new UpcomingDto(days, toPay, income, overdue, upcoming);
    }

    /** Bills and incomes as calendar events (E04-04, consumed by the unified calendar in E18). */
    @Transactional(readOnly = true)
    public List<CalendarEventDto> calendar(UUID userId, LocalDate from, LocalDate to) {
        if (ChronoUnit.DAYS.between(from, to) > 400) {
            throw new BadRequestException("RANGE_TOO_LARGE", "Choose a range of at most 400 days");
        }
        Map<UUID, RecurringItem> byId = itemsById(userId);
        Map<UUID, Category> cats = categories.all(userId);
        return bills.findByUserIdAndDueDateBetweenOrderByDueDateAsc(userId, from, to).stream()
                .filter(b -> byId.containsKey(b.getRecurringId()))
                .map(b -> {
                    RecurringItem i = byId.get(b.getRecurringId());
                    BillDto dto = toBillDto(b, i, cats);
                    String color = i.getDirection() == RecurringItem.Direction.INCOME ? "#16a34a"
                            : dto.overdue() ? "#dc2626" : "#f59e0b";
                    return new CalendarEventDto(b.getId(), i.getName() + " - " + Money.rs(b.getAmount()),
                            b.getDueDate(), true, color, i.getDirection() == RecurringItem.Direction.INCOME
                            ? "INCOME" : "BILL", b.getId(), b.getAmount(), dto.displayStatus());
                }).toList();
    }

    /**
     * Next expected income (E04-05). Used by safe-to-spend (E22). Prefers a pending recurring income, then the
     * payday from the profile.
     */
    @Transactional(readOnly = true)
    public NextIncomeDto nextIncome(UUID userId) {
        LocalDate today = clock.today();
        Map<UUID, RecurringItem> byId = itemsById(userId);
        var fromBills = bills.findByUserIdAndDueDateBetweenOrderByDueDateAsc(userId, today, today.plusDays(400))
                .stream()
                .filter(b -> b.getStatus() == BillInstance.Status.PENDING)
                .filter(b -> byId.containsKey(b.getRecurringId())
                        && byId.get(b.getRecurringId()).getDirection() == RecurringItem.Direction.INCOME)
                .findFirst();
        if (fromBills.isPresent()) {
            BillInstance b = fromBills.get();
            return new NextIncomeDto(b.getDueDate(), b.getAmount(), byId.get(b.getRecurringId()).getName(),
                    "RECURRING_INCOME");
        }
        Integer payday = userDirectory.paydayDay(userId).orElse(null);
        if (payday != null) {
            YearMonth month = YearMonth.from(today);
            LocalDate date = month.atDay(Math.min(payday, month.lengthOfMonth()));
            if (date.isBefore(today)) {
                YearMonth next = month.plusMonths(1);
                date = next.atDay(Math.min(payday, next.lengthOfMonth()));
            }
            return new NextIncomeDto(date, null, "Payday", "PROFILE_PAYDAY");
        }
        return new NextIncomeDto(null, null, null, "NONE");
    }

    /**
     * Due-date reminders (E04-03): for every pending bill whose due date is exactly one of its reminder offsets
     * away (default 3 and 1 days), send one in-app notification per offset.
     */
    @Transactional
    public int sendDueReminders() {
        LocalDate today = clock.today();
        int sent = 0;
        for (BillInstance bill : bills.findByStatusAndDueDateBetween(BillInstance.Status.PENDING, today,
                today.plusDays(31))) {
            RecurringItem item = items.findById(bill.getRecurringId()).orElse(null);
            if (item == null || !item.isActive() || item.getDirection() != RecurringItem.Direction.EXPENSE) {
                continue;
            }
            int daysLeft = (int) ChronoUnit.DAYS.between(today, bill.getDueDate());
            if (!item.reminderOffsetList().contains(daysLeft)) {
                continue;
            }
            if (bills.recordReminderIfAbsent(bill.getId(), (short) daysLeft) == 0) {
                continue;
            }
            boolean enabled = userDirectory.profile(bill.getUserId())
                    .map(UserProfile::isNotifyBillReminders).orElse(true);
            if (enabled) {
                String when = daysLeft == 0 ? "today" : daysLeft == 1 ? "tomorrow" : "in " + daysLeft + " days";
                notifications.notify(bill.getUserId(), "BILL_REMINDER",
                        daysLeft <= 1 ? Notification.Severity.WARNING : Notification.Severity.INFO,
                        item.getName() + " due " + when,
                        item.getName() + " of " + Money.rs(bill.getAmount())
                                + (item.getAmountType() == RecurringItem.AmountType.ESTIMATED ? " (estimated)" : "")
                                + " is due on " + bill.getDueDate() + ". Keep the money ready.",
                        "/bills?bill=" + bill.getId());
            }
            sent++;
        }
        return sent;
    }

    /** Transactions created by paying a bill, so forecasts can tell fixed from everyday spending (E22-04). */
    @Transactional(readOnly = true)
    public Set<UUID> settledTransactionIds(UUID userId, LocalDate from, LocalDate to) {
        // a bill can be paid before or after its due date
        return bills.findByUserIdAndDueDateBetweenOrderByDueDateAsc(userId, from.minusDays(60), to.plusDays(60)).stream()
                .map(BillInstance::getTransactionId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    // ---------- helpers ----------

    private void apply(UUID userId, RecurringItem item, RecurringRequest req) {
        if (req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw new BadRequestException("INVALID_DATES", "End date must be after the start date");
        }
        if (req.frequency() == RecurringItem.Frequency.WEEKLY && req.dueDay() > 7) {
            throw new BadRequestException("INVALID_DUE_DAY", "For weekly items the due day is 1 (Mon) to 7 (Sun)");
        }
        if (req.direction() == RecurringItem.Direction.EXPENSE) {
            if (req.categoryId() == null) {
                throw new BadRequestException("CATEGORY_REQUIRED", "Choose a category");
            }
            Category c = categories.get(userId, req.categoryId());
            if (categories.hasChildren(userId, c.getId())) {
                throw new BadRequestException("SUBCATEGORY_REQUIRED", "Choose a sub-category of " + c.getName());
            }
        }
        item.setName(req.name().trim());
        item.setDirection(req.direction());
        item.setAmount(Money.of(req.amount()));
        item.setAmountType(req.amountType() == null ? RecurringItem.AmountType.FIXED : req.amountType());
        item.setCategoryId(req.direction() == RecurringItem.Direction.EXPENSE ? req.categoryId() : null);
        item.setIncomeType(req.direction() == RecurringItem.Direction.INCOME
                ? (req.incomeType() == null ? Transaction.IncomeType.SALARY : req.incomeType()) : null);
        item.setWalletId(req.walletId());
        item.setFrequency(req.frequency());
        item.setDueDay(req.dueDay().shortValue());
        item.setDueMonth(req.dueMonth() == null ? null : req.dueMonth().shortValue());
        item.setStartDate(req.startDate());
        item.setEndDate(req.endDate());
        item.setReminderOffsets(req.reminderOffsets() == null ? "3,1" : req.reminderOffsets());
        if (req.active() != null) {
            item.setActive(req.active());
        }
    }

    private RecurringItem get(UUID userId, UUID id) {
        return items.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Recurring item"));
    }

    private BillInstance lockBill(UUID userId, UUID id) {
        return bills.lockByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Bill"));
    }

    private Map<UUID, RecurringItem> itemsById(UUID userId) {
        return items.findByUserIdOrderByNameAsc(userId).stream()
                .collect(Collectors.toMap(RecurringItem::getId, Function.identity()));
    }

    private RecurringDto toDto(RecurringItem i, Map<UUID, Category> cats) {
        Category c = i.getCategoryId() == null ? null : cats.get(i.getCategoryId());
        return new RecurringDto(i.getId(), i.getName(), i.getDirection(), i.getAmount(), i.getAmountType(),
                i.getCategoryId(), c == null ? null : c.getName(), c == null ? null : c.getIcon(),
                c == null ? null : c.getColor(), i.getIncomeType(), i.getWalletId(), i.getFrequency(),
                i.getDueDay(), i.getDueMonth() == null ? null : i.getDueMonth().intValue(), i.getStartDate(),
                i.getEndDate(), i.reminderOffsetList(), i.isActive(),
                i.isActive() ? Recurrence.next(i, clock.today()) : null);
    }

    private BillDto toBillDto(BillInstance b, RecurringItem i, Map<UUID, Category> cats) {
        LocalDate today = clock.today();
        boolean income = i.getDirection() == RecurringItem.Direction.INCOME;
        boolean overdue = b.getStatus() == BillInstance.Status.PENDING && b.getDueDate().isBefore(today);
        String status = switch (b.getStatus()) {
            case PENDING -> income ? (overdue ? "LATE" : "EXPECTED") : (overdue ? "OVERDUE" : "PENDING");
            case PAID -> income ? "RECEIVED" : "PAID";
            case SKIPPED -> "SKIPPED";
        };
        Category c = i.getCategoryId() == null ? null : cats.get(i.getCategoryId());
        return new BillDto(b.getId(), i.getId(), i.getName(), i.getDirection(), i.getAmountType(), b.getDueDate(),
                b.getAmount(), status, overdue, ChronoUnit.DAYS.between(today, b.getDueDate()), b.getTransactionId(),
                c == null ? (income ? "wallet" : "receipt") : c.getIcon(),
                c == null ? (income ? "#16a34a" : "#64748b") : c.getColor());
    }
}
