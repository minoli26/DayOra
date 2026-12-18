package com.dayora.finance.transaction.repository;

import com.dayora.finance.transaction.domain.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID>,
        JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndCategoryIdIn(UUID userId, Collection<UUID> categoryIds);

    /** Transactions that use a wallet, including transfers into it. */
    @org.springframework.data.jpa.repository.Query(
            "select count(t) from Transaction t where t.userId = :userId and (t.walletId = :walletId or t.toWalletId = :walletId)")
    long countUsingWallet(UUID userId, UUID walletId);

    /** Net movement per wallet: [walletId, signed amount]. Expense and outgoing transfers are negative. */
    @Query("""
            select t.walletId, sum(case when t.type = com.dayora.finance.transaction.domain.Transaction.Type.INCOME
                                        then t.amount else -t.amount end)
            from Transaction t where t.userId = :userId group by t.walletId
            """)
    List<Object[]> outflowAndIncomeByWallet(UUID userId);

    @Query("""
            select t.toWalletId, sum(t.amount) from Transaction t
            where t.userId = :userId and t.type = com.dayora.finance.transaction.domain.Transaction.Type.TRANSFER
            group by t.toWalletId
            """)
    List<Object[]> incomingTransfersByWallet(UUID userId);

    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
            where t.userId = :userId and t.type = com.dayora.finance.transaction.domain.Transaction.Type.EXPENSE
              and t.occurredAt >= :from and t.occurredAt < :to
              and (:allCategories = true or t.categoryId in :categoryIds)
            """)
    BigDecimal sumExpenses(UUID userId, Instant from, Instant to, boolean allCategories,
                           Collection<UUID> categoryIds);

    @Query("""
            select t from Transaction t
            where t.userId = :userId and t.type in :types and t.occurredAt >= :from and t.occurredAt < :to
            order by t.occurredAt asc
            """)
    List<Transaction> findInRange(UUID userId, Collection<Transaction.Type> types, Instant from, Instant to);
}
