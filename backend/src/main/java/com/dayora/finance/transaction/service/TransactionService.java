package com.dayora.finance.transaction.service;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.storage.StorageService;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.domain.Wallet;
import com.dayora.finance.transaction.dto.TransactionDtos.DayTotal;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionFilter;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionPage;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import com.dayora.finance.transaction.event.TransactionChangedEvent.Change;
import com.dayora.finance.transaction.repository.TransactionRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Record, edit, delete and search transactions (E02-01, E02-02, E02-05, E02-06, E02-09). */
@Service
public class TransactionService {

    public static final int MAX_EXPORT_ROWS = 10_000;

    private final TransactionRepository transactions;
    private final CategoryService categories;
    private final WalletService wallets;
    private final StorageService storage;
    private final ApplicationEventPublisher events;
    private final AppClock clock;

    public TransactionService(TransactionRepository transactions, CategoryService categories, WalletService wallets,
                              StorageService storage, ApplicationEventPublisher events, AppClock clock) {
        this.transactions = transactions;
        this.categories = categories;
        this.wallets = wallets;
        this.storage = storage;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public TransactionDto create(UUID userId, TransactionRequest req) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        apply(userId, t, req);
        transactions.save(t);
        publish(t, Change.CREATED);
        return toDto(userId, t, true);
    }

    @Transactional
    public TransactionDto update(UUID userId, UUID id, TransactionRequest req) {
        Transaction t = get(userId, id);
        apply(userId, t, req);
        publish(t, Change.UPDATED);
        return toDto(userId, t, true);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        Transaction t = get(userId, id);
        if (t.getReceiptKey() != null) {
            storage.delete(userId, t.getReceiptKey());
        }
        transactions.delete(t);
        publish(t, Change.DELETED);
    }

    @Transactional(readOnly = true)
    public TransactionDto find(UUID userId, UUID id) {
        return toDto(userId, get(userId, id), true);
    }

    @Transactional(readOnly = true)
    public TransactionPage search(UUID userId, TransactionFilter filter, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<Transaction> result = transactions.findAll(spec(userId, filter),
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "occurredAt")));
        Lookups lookups = lookups(userId);
        List<TransactionDto> items = result.getContent().stream()
                .map(t -> toDto(t, lookups, false)).toList();
        return new TransactionPage(items, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), dailyTotals(userId, result.getContent()));
    }

    /** All rows matching the filter (CSV export, E07-06). */
    @Transactional(readOnly = true)
    public List<TransactionDto> searchAll(UUID userId, TransactionFilter filter) {
        Lookups lookups = lookups(userId);
        return transactions.findAll(spec(userId, filter),
                        PageRequest.of(0, MAX_EXPORT_ROWS, Sort.by(Sort.Direction.DESC, "occurredAt")))
                .map(t -> toDto(t, lookups, false)).getContent();
    }

    // ---------- receipts (E02-09) ----------

    @Transactional(readOnly = true)
    public StorageService.PresignedUpload receiptUploadUrl(UUID userId, UUID id, String fileName, String contentType,
                                                           long size) {
        get(userId, id);
        if (!contentType.startsWith("image/")) {
            throw new BadRequestException("FILE_TYPE_NOT_ALLOWED", "Receipts must be images");
        }
        return storage.presignUpload(userId, "receipts", fileName, contentType, size);
    }

    @Transactional
    public TransactionDto attachReceipt(UUID userId, UUID id, String key) {
        Transaction t = get(userId, id);
        storage.requireOwned(userId, key);
        if (t.getReceiptKey() != null && !t.getReceiptKey().equals(key)) {
            storage.delete(userId, t.getReceiptKey());
        }
        t.setReceiptKey(key);
        return toDto(userId, t, true);
    }

    @Transactional
    public TransactionDto removeReceipt(UUID userId, UUID id) {
        Transaction t = get(userId, id);
        if (t.getReceiptKey() != null) {
            storage.delete(userId, t.getReceiptKey());
            t.setReceiptKey(null);
        }
        return toDto(userId, t, true);
    }

    // ---------- internals ----------

    Transaction get(UUID userId, UUID id) {
        return transactions.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Transaction"));
    }

    private void apply(UUID userId, Transaction t, TransactionRequest req) {
        if (req.amount() == null || req.amount().signum() <= 0) {
            throw new BadRequestException("INVALID_AMOUNT", "Amount must be greater than 0");
        }
        Wallet wallet = req.walletId() == null ? wallets.defaultWallet(userId) : wallets.get(userId, req.walletId());
        t.setType(req.type());
        t.setAmount(Money.of(req.amount()));
        t.setWalletId(wallet.getId());
        t.setOccurredAt(req.occurredAt() == null ? clock.now() : req.occurredAt());
        t.setNote(blankToNull(req.note()));
        t.setMerchant(blankToNull(req.merchant()));
        t.setPaymentMethod(req.paymentMethod() == null ? Transaction.PaymentMethod.CASH : req.paymentMethod());
        t.setCategoryId(null);
        t.setIncomeType(null);
        t.setToWalletId(null);

        switch (req.type()) {
            case EXPENSE -> {
                if (req.categoryId() == null) {
                    throw new BadRequestException("CATEGORY_REQUIRED", "Choose a category");
                }
                Category category = categories.get(userId, req.categoryId());
                if (categories.hasChildren(userId, category.getId())) {
                    throw new BadRequestException("SUBCATEGORY_REQUIRED",
                            "Choose a sub-category of " + category.getName());
                }
                t.setCategoryId(category.getId());
            }
            case INCOME -> {
                if (req.incomeType() == null) {
                    throw new BadRequestException("INCOME_TYPE_REQUIRED", "Choose the income type");
                }
                t.setIncomeType(req.incomeType());
            }
            case TRANSFER -> {
                if (req.toWalletId() == null || req.toWalletId().equals(wallet.getId())) {
                    throw new BadRequestException("INVALID_TRANSFER", "Choose a different wallet to transfer to");
                }
                t.setToWalletId(wallets.get(userId, req.toWalletId()).getId());
            }
        }
    }

    private void publish(Transaction t, Change change) {
        events.publishEvent(new TransactionChangedEvent(t.getUserId(), t.getId(), change, t.getType(),
                t.getCategoryId(), t.getOccurredAt()));
    }

    private Specification<Transaction> spec(UUID userId, TransactionFilter f) {
        List<Specification<Transaction>> parts = new ArrayList<>();
        parts.add((root, q, cb) -> cb.equal(root.get("userId"), userId));
        if (f != null) {
            if (f.from() != null) {
                Instant from = clock.startOfDay(f.from());
                parts.add((root, q, cb) -> cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
            }
            if (f.to() != null) {
                Instant to = clock.startOfDay(f.to().plusDays(1));
                parts.add((root, q, cb) -> cb.lessThan(root.get("occurredAt"), to));
            }
            if (f.categoryId() != null) {
                Set<UUID> ids = categories.descendantIds(userId, f.categoryId());
                parts.add((root, q, cb) -> root.get("categoryId").in(ids));
            }
            if (f.type() != null) {
                parts.add((root, q, cb) -> cb.equal(root.get("type"), f.type()));
            }
            if (f.walletId() != null) {
                parts.add((root, q, cb) -> cb.or(cb.equal(root.get("walletId"), f.walletId()),
                        cb.equal(root.get("toWalletId"), f.walletId())));
            }
            if (f.minAmount() != null) {
                parts.add((root, q, cb) -> cb.greaterThanOrEqualTo(root.get("amount"), f.minAmount()));
            }
            if (f.maxAmount() != null) {
                parts.add((root, q, cb) -> cb.lessThanOrEqualTo(root.get("amount"), f.maxAmount()));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase().replace("%", "\\%").replace("_", "\\_") + "%";
                parts.add((root, q, cb) -> cb.or(cb.like(cb.lower(root.get("note")), like),
                        cb.like(cb.lower(root.get("merchant")), like)));
            }
        }
        return Specification.allOf(parts);
    }

    /** Full-day totals for each day that appears on the current page. */
    private List<DayTotal> dailyTotals(UUID userId, List<Transaction> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        LocalDate min = page.stream().map(t -> clock.toLocalDate(t.getOccurredAt())).min(LocalDate::compareTo)
                .orElseThrow();
        LocalDate max = page.stream().map(t -> clock.toLocalDate(t.getOccurredAt())).max(LocalDate::compareTo)
                .orElseThrow();
        Set<LocalDate> days = new java.util.HashSet<>(page.stream()
                .map(t -> clock.toLocalDate(t.getOccurredAt())).toList());
        Map<LocalDate, BigDecimal[]> totals = new TreeMap<>(java.util.Comparator.reverseOrder());
        for (Transaction t : transactions.findInRange(userId,
                List.of(Transaction.Type.EXPENSE, Transaction.Type.INCOME),
                clock.startOfDay(min), clock.startOfDay(max.plusDays(1)))) {
            LocalDate d = clock.toLocalDate(t.getOccurredAt());
            if (!days.contains(d)) {
                continue;
            }
            BigDecimal[] pair = totals.computeIfAbsent(d, k -> new BigDecimal[]{Money.ZERO, Money.ZERO});
            int idx = t.getType() == Transaction.Type.EXPENSE ? 0 : 1;
            pair[idx] = pair[idx].add(t.getAmount());
        }
        days.forEach(d -> totals.putIfAbsent(d, new BigDecimal[]{Money.ZERO, Money.ZERO}));
        return totals.entrySet().stream().map(e -> new DayTotal(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();
    }

    private record Lookups(Map<UUID, Category> categories, Map<UUID, String> wallets) {
    }

    private Lookups lookups(UUID userId) {
        return new Lookups(categories.all(userId), wallets.names(userId));
    }

    private TransactionDto toDto(UUID userId, Transaction t, boolean withReceiptUrl) {
        return toDto(t, lookups(userId), withReceiptUrl);
    }

    private TransactionDto toDto(Transaction t, Lookups l, boolean withReceiptUrl) {
        Category c = t.getCategoryId() == null ? null : l.categories().get(t.getCategoryId());
        Category parent = c == null || c.getParentId() == null ? null : l.categories().get(c.getParentId());
        String receiptUrl = null;
        if (withReceiptUrl && t.getReceiptKey() != null) {
            receiptUrl = storage.presignDownload(t.getUserId(), t.getReceiptKey());
        }
        return new TransactionDto(t.getId(), t.getType(), t.getAmount(), t.getWalletId(),
                l.wallets().get(t.getWalletId()), t.getToWalletId(),
                t.getToWalletId() == null ? null : l.wallets().get(t.getToWalletId()),
                t.getCategoryId(), c == null ? null : c.getName(), parent == null ? null : parent.getName(),
                c == null ? null : c.getIcon(), c == null ? null : c.getColor(),
                t.getPaymentMethod(), t.getIncomeType(), t.getOccurredAt(), t.getNote(), t.getMerchant(),
                t.getReceiptKey() != null, receiptUrl);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
