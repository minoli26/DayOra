package com.dayora.finance.transaction.service;

import com.dayora.auth.event.UserRegisteredEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Prepares finance data for every new account (E01-06 "default categories created for the user"):
 * a Cash wallet and the default category tree. Runs inside the registration transaction.
 */
@Component
public class FinanceAccountSetup {

    private final CategoryService categories;
    private final WalletService wallets;

    public FinanceAccountSetup(CategoryService categories, WalletService wallets) {
        this.categories = categories;
        this.wallets = wallets;
    }

    @EventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        wallets.createDefault(event.userId());
        categories.createDefaults(event.userId());
    }
}
