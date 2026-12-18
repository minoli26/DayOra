package com.dayora.finance.transaction.service;

import com.dayora.common.domain.Money;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.finance.transaction.domain.Wallet;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletDto;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletSummary;
import com.dayora.finance.transaction.dto.TransactionDtos.WalletUpdateRequest;
import com.dayora.finance.transaction.repository.TransactionRepository;
import com.dayora.finance.transaction.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Wallets and balances (E02-07). Balance = opening + income - expenses - transfers out + transfers in. */
@Service
public class WalletService {

    private final WalletRepository wallets;
    private final TransactionRepository transactions;

    public WalletService(WalletRepository wallets, TransactionRepository transactions) {
        this.wallets = wallets;
        this.transactions = transactions;
    }

    @Transactional
    public Wallet createDefault(UUID userId) {
        Wallet w = new Wallet();
        w.setUserId(userId);
        w.setName("Cash");
        w.setType(Wallet.Type.CASH);
        return wallets.save(w);
    }

    @Transactional(readOnly = true)
    public WalletSummary summary(UUID userId) {
        Map<UUID, BigDecimal> movement = balances(userId);
        List<WalletDto> list = wallets.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(w -> toDto(w, movement)).toList();
        BigDecimal total = list.stream().map(WalletDto::balance).reduce(Money.ZERO, BigDecimal::add);
        return new WalletSummary(total, list);
    }

    /** Total balance across all wallets (used by dashboards and, later, safe-to-spend). */
    @Transactional(readOnly = true)
    public BigDecimal totalBalance(UUID userId) {
        return summary(userId).totalBalance();
    }

    @Transactional
    public WalletDto create(UUID userId, WalletRequest req) {
        Wallet w = new Wallet();
        w.setUserId(userId);
        w.setName(req.name().trim());
        w.setType(req.type());
        w.setOpeningBalance(Money.of(req.openingBalance()));
        wallets.save(w);
        return toDto(w, Map.of());
    }

    @Transactional
    public WalletDto update(UUID userId, UUID id, WalletUpdateRequest req) {
        Wallet w = get(userId, id);
        if (req.name() != null) w.setName(req.name().trim());
        if (req.type() != null) w.setType(req.type());
        if (req.archived() != null) w.setArchived(req.archived());
        return toDto(w, balances(userId));
    }

    /**
     * Deletes a wallet that was never used (e.g. added by mistake). A wallet with transactions must be archived
     * instead, so the history and the other balances stay correct.
     */
    @Transactional
    public void delete(UUID userId, UUID id) {
        Wallet w = get(userId, id);
        long used = transactions.countUsingWallet(userId, id);
        if (used > 0) {
            throw new BadRequestException("WALLET_IN_USE", "This wallet has " + used + (used == 1 ? " transaction" : " transactions")
                    + ", so it can't be deleted. Archive it to hide it instead.");
        }
        wallets.delete(w);
    }

    @Transactional(readOnly = true)
    public Wallet get(UUID userId, UUID id) {
        return wallets.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Wallet"));
    }

    @Transactional
    public Wallet defaultWallet(UUID userId) {
        return wallets.findFirstByUserIdAndArchivedFalseOrderByCreatedAtAsc(userId)
                .orElseGet(() -> createDefault(userId));
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> names(UUID userId) {
        Map<UUID, String> names = new HashMap<>();
        wallets.findByUserIdOrderByCreatedAtAsc(userId).forEach(w -> names.put(w.getId(), w.getName()));
        return names;
    }

    private Map<UUID, BigDecimal> balances(UUID userId) {
        Map<UUID, BigDecimal> movement = new HashMap<>();
        for (Object[] row : transactions.outflowAndIncomeByWallet(userId)) {
            movement.merge((UUID) row[0], (BigDecimal) row[1], BigDecimal::add);
        }
        for (Object[] row : transactions.incomingTransfersByWallet(userId)) {
            movement.merge((UUID) row[0], (BigDecimal) row[1], BigDecimal::add);
        }
        return movement;
    }

    private static WalletDto toDto(Wallet w, Map<UUID, BigDecimal> movement) {
        BigDecimal balance = Money.of(w.getOpeningBalance().add(movement.getOrDefault(w.getId(), BigDecimal.ZERO)));
        return new WalletDto(w.getId(), w.getName(), w.getType(), Money.of(w.getOpeningBalance()), balance,
                w.isArchived());
    }
}
