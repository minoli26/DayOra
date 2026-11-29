package com.dayora.finance.transaction.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Favourite;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteDto;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteSuggestion;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.repository.FavouriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/** One-tap quick-add favourites and automatic suggestions of frequent expenses (E02-08). */
@Service
public class FavouriteService {

    static final int SUGGEST_MIN_USES = 3;
    static final Duration SUGGEST_WINDOW = Duration.ofDays(60);

    private final FavouriteRepository favourites;
    private final CategoryService categories;
    private final TransactionService transactions;
    private final TransactionQueries queries;
    private final AppClock clock;

    public FavouriteService(FavouriteRepository favourites, CategoryService categories,
                            TransactionService transactions, TransactionQueries queries, AppClock clock) {
        this.favourites = favourites;
        this.categories = categories;
        this.transactions = transactions;
        this.queries = queries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<FavouriteDto> list(UUID userId) {
        Map<UUID, Category> cats = categories.all(userId);
        return favourites.findByUserIdOrderByUseCountDescLabelAsc(userId).stream()
                .map(f -> toDto(f, cats.get(f.getCategoryId()))).toList();
    }

    @Transactional
    public FavouriteDto create(UUID userId, FavouriteRequest req) {
        Category c = categories.get(userId, req.categoryId());
        if (categories.hasChildren(userId, c.getId())) {
            throw new BadRequestException("SUBCATEGORY_REQUIRED", "Choose a sub-category of " + c.getName());
        }
        Favourite f = new Favourite();
        f.setUserId(userId);
        f.setLabel(req.label().trim());
        f.setAmount(req.amount());
        f.setCategoryId(c.getId());
        f.setWalletId(req.walletId());
        f.setPaymentMethod(req.paymentMethod() == null ? Transaction.PaymentMethod.CASH : req.paymentMethod());
        f.setNote(req.note());
        favourites.save(f);
        return toDto(f, c);
    }

    /** Creates a favourite from an existing expense ("create favourites from any transaction"). */
    @Transactional
    public FavouriteDto createFromTransaction(UUID userId, UUID transactionId) {
        Transaction t = transactions.get(userId, transactionId);
        if (t.getType() != Transaction.Type.EXPENSE) {
            throw new BadRequestException("NOT_AN_EXPENSE", "Only expenses can become favourites");
        }
        Category c = categories.get(userId, t.getCategoryId());
        String label = t.getNote() != null ? t.getNote() : c.getName();
        return create(userId, new FavouriteRequest(label.length() > 60 ? label.substring(0, 60) : label,
                t.getAmount(), t.getCategoryId(), t.getWalletId(), t.getPaymentMethod(), t.getNote()));
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        favourites.delete(get(userId, id));
    }

    /** One tap: records the expense now with the favourite values. */
    @Transactional
    public TransactionDto use(UUID userId, UUID id) {
        Favourite f = get(userId, id);
        f.setUseCount(f.getUseCount() + 1);
        f.setLastUsedAt(clock.now());
        return transactions.create(userId, new TransactionRequest(Transaction.Type.EXPENSE, f.getAmount(),
                f.getWalletId(), null, f.getCategoryId(), f.getPaymentMethod(), null, clock.now(),
                f.getNote() == null ? f.getLabel() : f.getNote(), null));
    }

    /**
     * Expenses repeated at least 3 times in the last 60 days with the same category, amount and note,
     * that are not a favourite yet - most used first.
     */
    @Transactional(readOnly = true)
    public List<FavouriteSuggestion> suggestions(UUID userId) {
        Map<UUID, Category> cats = categories.all(userId);
        List<Favourite> existing = favourites.findByUserIdOrderByUseCountDescLabelAsc(userId);
        var points = queries.points(userId, List.of(Transaction.Type.EXPENSE),
                clock.now().minus(SUGGEST_WINDOW), clock.now().plusSeconds(1));
        record Key(UUID categoryId, BigDecimal amount, String note) {
        }
        Map<Key, Long> counts = points.stream().collect(Collectors.groupingBy(
                p -> new Key(p.categoryId(), p.amount().stripTrailingZeros(),
                        p.note() == null ? "" : p.note().trim().toLowerCase(Locale.ROOT)),
                Collectors.counting()));
        return counts.entrySet().stream()
                .filter(e -> e.getValue() >= SUGGEST_MIN_USES)
                .filter(e -> existing.stream().noneMatch(f -> Objects.equals(f.getCategoryId(), e.getKey().categoryId())
                        && f.getAmount().compareTo(e.getKey().amount()) == 0))
                .sorted(Map.Entry.<Key, Long>comparingByValue().reversed())
                .limit(5)
                .map(e -> {
                    Category c = cats.get(e.getKey().categoryId());
                    String name = c == null ? "Expense" : c.getName();
                    String label = e.getKey().note().isBlank() ? name : capitalise(e.getKey().note());
                    return new FavouriteSuggestion(label, e.getKey().amount().setScale(2), e.getKey().categoryId(),
                            name, e.getValue());
                })
                .sorted(Comparator.comparingLong(FavouriteSuggestion::timesUsed).reversed())
                .toList();
    }

    private Favourite get(UUID userId, UUID id) {
        return favourites.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Favourite"));
    }

    private static String capitalise(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static FavouriteDto toDto(Favourite f, Category c) {
        return new FavouriteDto(f.getId(), f.getLabel(), f.getAmount(), f.getCategoryId(),
                c == null ? null : c.getName(), c == null ? null : c.getIcon(), c == null ? null : c.getColor(),
                f.getWalletId(), f.getPaymentMethod(), f.getNote(), f.getUseCount());
    }
}
