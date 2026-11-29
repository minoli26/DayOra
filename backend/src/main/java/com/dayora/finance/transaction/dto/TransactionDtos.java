package com.dayora.finance.transaction.dto;

import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.domain.Wallet;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Request / response bodies of the transactions, categories, wallets and favourites APIs (E02). */
public final class TransactionDtos {

    private TransactionDtos() {
    }

    // ---------- transactions ----------

    /** Create or update a transaction. Date defaults to now and wallet to the first wallet. */
    public record TransactionRequest(
            @NotNull Transaction.Type type,
            @NotNull @DecimalMin(value = "0.01", message = "must be greater than 0") @Digits(integer = 12, fraction = 2)
            BigDecimal amount,
            UUID walletId,
            UUID toWalletId,
            UUID categoryId,
            Transaction.PaymentMethod paymentMethod,
            Transaction.IncomeType incomeType,
            Instant occurredAt,
            @Size(max = 500) String note,
            @Size(max = 120) String merchant) {
    }

    public record TransactionDto(
            UUID id,
            Transaction.Type type,
            BigDecimal amount,
            UUID walletId,
            String walletName,
            UUID toWalletId,
            String toWalletName,
            UUID categoryId,
            String categoryName,
            String parentCategoryName,
            String categoryIcon,
            String categoryColor,
            Transaction.PaymentMethod paymentMethod,
            Transaction.IncomeType incomeType,
            Instant occurredAt,
            String note,
            String merchant,
            boolean hasReceipt,
            String receiptUrl) {
    }

    public record TransactionFilter(
            LocalDate from,
            LocalDate to,
            UUID categoryId,
            Transaction.Type type,
            UUID walletId,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String q) {
    }

    public record DayTotal(LocalDate date, BigDecimal expense, BigDecimal income) {
    }

    public record TransactionPage(List<TransactionDto> items, int page, int size, long totalItems, int totalPages,
                                  List<DayTotal> dailyTotals) {
    }

    public record ReceiptUploadRequest(@NotBlank String fileName, @NotBlank String contentType,
                                       @Positive long size) {
    }

    public record ReceiptAttachRequest(@NotBlank String key) {
    }

    // ---------- categories ----------

    public record CategoryRequest(
            @NotBlank @Size(max = 60) String name,
            UUID parentId,
            @Size(max = 40) String icon,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #22c55e") String color) {
    }

    public record CategoryUpdateRequest(
            @Size(min = 1, max = 60) String name,
            @Size(max = 40) String icon,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #22c55e") String color,
            Boolean hidden) {
    }

    public record CategoryDto(UUID id, UUID parentId, String name, String icon, String color, boolean hidden,
                              boolean system, List<CategoryDto> children) {
    }

    // ---------- wallets ----------

    public record WalletRequest(@NotBlank @Size(max = 60) String name, @NotNull Wallet.Type type,
                                @Digits(integer = 12, fraction = 2) BigDecimal openingBalance) {
    }

    public record WalletUpdateRequest(@Size(min = 1, max = 60) String name, Wallet.Type type, Boolean archived) {
    }

    public record WalletDto(UUID id, String name, Wallet.Type type, BigDecimal openingBalance, BigDecimal balance,
                            boolean archived) {
    }

    public record WalletSummary(BigDecimal totalBalance, List<WalletDto> wallets) {
    }

    public record TransferRequest(
            @NotNull UUID fromWalletId,
            @NotNull UUID toWalletId,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            Instant occurredAt,
            @Size(max = 500) String note) {
    }

    // ---------- favourites ----------

    public record FavouriteRequest(
            @NotBlank @Size(max = 60) String label,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull UUID categoryId,
            UUID walletId,
            Transaction.PaymentMethod paymentMethod,
            @Size(max = 500) String note) {
    }

    public record FavouriteDto(UUID id, String label, BigDecimal amount, UUID categoryId, String categoryName,
                               String categoryIcon, String categoryColor, UUID walletId,
                               Transaction.PaymentMethod paymentMethod, String note, int useCount) {
    }

    /** A frequently repeated expense that is not a favourite yet. */
    public record FavouriteSuggestion(String label, BigDecimal amount, UUID categoryId, String categoryName,
                                      long timesUsed) {
    }
}
