package com.dayora.finance.transaction.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryDto;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryUpdateRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteDto;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.FavouriteSuggestion;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.TransferRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletDto;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletSummary;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletUpdateRequest;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.FavouriteService;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.finance.transaction.service.WalletService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Categories (E02-03/04), wallets and transfers (E02-07), quick-add favourites (E02-08). */
@Tag(name = "Finance setup")
@RestController
public class FinanceSetupController {

    private final CategoryService categories;
    private final WalletService wallets;
    private final FavouriteService favourites;
    private final TransactionService transactions;

    public FinanceSetupController(CategoryService categories, WalletService wallets, FavouriteService favourites,
                                  TransactionService transactions) {
        this.categories = categories;
        this.wallets = wallets;
        this.favourites = favourites;
        this.transactions = transactions;
    }

    // ---------- categories ----------

    @GetMapping("/api/categories")
    public List<CategoryDto> categories(@RequestParam(defaultValue = "false") boolean includeHidden) {
        return categories.tree(CurrentUser.id(), includeHidden);
    }

    @PostMapping("/api/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto createCategory(@Valid @RequestBody CategoryRequest req) {
        return categories.create(CurrentUser.id(), req);
    }

    @PatchMapping("/api/categories/{id}")
    public CategoryDto updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryUpdateRequest req) {
        return categories.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/api/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable UUID id) {
        categories.delete(CurrentUser.id(), id);
    }

    // ---------- wallets ----------

    @GetMapping("/api/wallets")
    public WalletSummary wallets() {
        return wallets.summary(CurrentUser.id());
    }

    @PostMapping("/api/wallets")
    @ResponseStatus(HttpStatus.CREATED)
    public WalletDto createWallet(@Valid @RequestBody WalletRequest req) {
        return wallets.create(CurrentUser.id(), req);
    }

    @PatchMapping("/api/wallets/{id}")
    public WalletDto updateWallet(@PathVariable UUID id, @Valid @RequestBody WalletUpdateRequest req) {
        return wallets.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/api/wallets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWallet(@PathVariable UUID id) {
        wallets.delete(CurrentUser.id(), id);
    }

    @PostMapping("/api/wallets/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto transfer(@Valid @RequestBody TransferRequest req) {
        return transactions.create(CurrentUser.id(), new TransactionRequest(Transaction.Type.TRANSFER, req.amount(),
                req.fromWalletId(), req.toWalletId(), null, Transaction.PaymentMethod.BANK_TRANSFER, null,
                req.occurredAt(), req.note(), null));
    }

    // ---------- favourites ----------

    @GetMapping("/api/favourites")
    public List<FavouriteDto> favourites() {
        return favourites.list(CurrentUser.id());
    }

    @GetMapping("/api/favourites/suggestions")
    public List<FavouriteSuggestion> suggestions() {
        return favourites.suggestions(CurrentUser.id());
    }

    @PostMapping("/api/favourites")
    @ResponseStatus(HttpStatus.CREATED)
    public FavouriteDto createFavourite(@Valid @RequestBody FavouriteRequest req) {
        return favourites.create(CurrentUser.id(), req);
    }

    @PostMapping("/api/favourites/from-transaction/{transactionId}")
    @ResponseStatus(HttpStatus.CREATED)
    public FavouriteDto fromTransaction(@PathVariable UUID transactionId) {
        return favourites.createFromTransaction(CurrentUser.id(), transactionId);
    }

    @PostMapping("/api/favourites/{id}/use")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto use(@PathVariable UUID id) {
        return favourites.use(CurrentUser.id(), id);
    }

    @DeleteMapping("/api/favourites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFavourite(@PathVariable UUID id) {
        favourites.delete(CurrentUser.id(), id);
    }
}
