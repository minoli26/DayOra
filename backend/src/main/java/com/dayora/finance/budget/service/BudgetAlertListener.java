package com.dayora.finance.budget.service;

import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.event.TransactionChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** Re-checks budget thresholds after an expense is committed (E03-03). */
@Component
public class BudgetAlertListener {

    private static final Logger log = LoggerFactory.getLogger(BudgetAlertListener.class);

    private final BudgetService budgets;

    public BudgetAlertListener(BudgetService budgets) {
        this.budgets = budgets;
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onTransactionChanged(TransactionChangedEvent event) {
        if (event.type() != Transaction.Type.EXPENSE) {
            return;
        }
        try {
            budgets.evaluateAlerts(event.userId());
        } catch (RuntimeException e) {
            log.warn("Budget alert evaluation failed for user {}: {}", event.userId(), e.getMessage());
        }
    }
}
