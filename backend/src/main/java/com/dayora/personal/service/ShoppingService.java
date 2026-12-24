package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.personal.domain.ShoppingItem;
import com.dayora.personal.repository.ShoppingItemRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** E17-05: shopping list; buying an item can record the expense through the finance module. */
@Service
public class ShoppingService {

    /** Root category and the sub-category used when the root has children (expenses need a leaf category). */
    record Target(String root, String child) {
    }

    static final Target GROCERIES = new Target("Food", "Groceries");
    static final Target SHOPPING = new Target("Shopping", "Shopping list");
    static final Target FALLBACK = new Target("Others", "Shopping list");

    private final ShoppingItemRepository items;
    private final TransactionService transactions;
    private final CategoryService categories;
    private final AppClock clock;

    public ShoppingService(ShoppingItemRepository items, TransactionService transactions, CategoryService categories,
                           AppClock clock) {
        this.items = items;
        this.transactions = transactions;
        this.categories = categories;
        this.clock = clock;
    }

    public record ItemRequest(@NotBlank @Size(max = 100) String name, @Size(max = 30) String quantity,
                              @NotNull ShoppingItem.Kind kind,
                              @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal estimatedPrice) {
    }

    public record BuyRequest(@DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
                             boolean recordExpense) {
    }

    public record ItemDto(UUID id, String name, String quantity, ShoppingItem.Kind kind, BigDecimal estimatedPrice,
                          boolean bought, Instant boughtAt, BigDecimal price, UUID transactionId, String categoryName) {
    }

    @Transactional(readOnly = true)
    public List<ItemDto> list(UUID userId) {
        return items.findByUserIdOrderByBoughtAscCreatedAtAsc(userId).stream().map(ShoppingService::dto).toList();
    }

    @Transactional
    public ItemDto add(UUID userId, ItemRequest req) {
        ShoppingItem i = new ShoppingItem();
        i.setUserId(userId);
        apply(i, req);
        return dto(items.save(i));
    }

    @Transactional
    public ItemDto update(UUID userId, UUID id, ItemRequest req) {
        ShoppingItem i = require(userId, id);
        apply(i, req);
        return dto(i);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        items.delete(require(userId, id));
    }

    /** Marks the item bought and, unless the user opts out, records an expense in Food or Shopping. */
    @Transactional
    public ItemDto buy(UUID userId, UUID id, BuyRequest req) {
        ShoppingItem i = lock(userId, id);
        if (i.isBought()) {
            throw new BadRequestException("ALREADY_BOUGHT", "This item is already marked as bought.");
        }
        if (req.recordExpense() && req.price() == null) {
            throw new BadRequestException("PRICE_REQUIRED", "Enter the price to record the expense.");
        }
        i.setBought(true);
        i.setBoughtAt(clock.now());
        i.setPrice(req.price());
        if (req.recordExpense()) {
            Category category = leafCategory(userId, i.getKind() == ShoppingItem.Kind.GROCERY ? GROCERIES : SHOPPING);
            String note = "Shopping list: " + i.getName() + (i.getQuantity() != null ? " x " + i.getQuantity() : "");
            var tx = transactions.create(userId, new TransactionRequest(Transaction.Type.EXPENSE, req.price(), null, null,
                    category.getId(), null, null, i.getBoughtAt(), note, null));
            i.setTransactionId(tx.id());
            i.setCategoryName(category.getName());
        }
        return dto(i);
    }

    /** Puts the item back on the list and deletes the expense it created. */
    @Transactional
    public ItemDto unbuy(UUID userId, UUID id) {
        ShoppingItem i = lock(userId, id);
        if (i.getTransactionId() != null) {
            try {
                transactions.delete(userId, i.getTransactionId());
            } catch (NotFoundException ignored) {
                // The expense was already deleted on the transactions page.
            }
        }
        i.setBought(false);
        i.setBoughtAt(null);
        i.setPrice(null);
        i.setTransactionId(null);
        i.setCategoryName(null);
        return dto(i);
    }

    /** Removes bought items from the list; their expenses stay. */
    @Transactional
    public void clearBought(UUID userId) {
        items.deleteAll(items.findByUserIdAndBoughtTrue(userId));
    }

    private Category leafCategory(UUID userId, Target target) {
        Collection<Category> all = categories.all(userId).values();
        Optional<Category> root = findRoot(all, target.root());
        if (root.isEmpty()) {
            if (target == FALLBACK) {
                throw new BadRequestException("NO_CATEGORY", "Add a Shopping category to record shopping expenses.");
            }
            return leafCategory(userId, FALLBACK);
        }
        if (!categories.hasChildren(userId, root.get().getId())) {
            return root.get();
        }
        UUID rootId = root.get().getId();
        return all.stream().filter(c -> rootId.equals(c.getParentId()) && c.getName().equalsIgnoreCase(target.child()))
                .findFirst()
                .orElseGet(() -> categories.get(userId,
                        categories.create(userId, new CategoryRequest(target.child(), rootId, "shopping-cart", null)).id()));
    }

    private static Optional<Category> findRoot(Collection<Category> all, String name) {
        return all.stream().filter(c -> c.getParentId() == null && c.getName().equalsIgnoreCase(name)).findFirst();
    }

    private void apply(ShoppingItem i, ItemRequest req) {
        i.setName(req.name().trim());
        i.setQuantity(req.quantity() == null || req.quantity().isBlank() ? null : req.quantity().trim());
        i.setKind(req.kind());
        i.setEstimatedPrice(req.estimatedPrice());
    }

    private ShoppingItem require(UUID userId, UUID id) {
        return items.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Shopping item"));
    }

    private ShoppingItem lock(UUID userId, UUID id) {
        return items.lockByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Shopping item"));
    }

    private static ItemDto dto(ShoppingItem i) {
        return new ItemDto(i.getId(), i.getName(), i.getQuantity(), i.getKind(), i.getEstimatedPrice(), i.isBought(),
                i.getBoughtAt(), i.getPrice(), i.getTransactionId(), i.getCategoryName());
    }
}
