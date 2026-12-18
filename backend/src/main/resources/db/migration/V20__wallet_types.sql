-- More wallet types: credit cards (balance is usually what you owe, so it can go below zero) and savings accounts.
ALTER TABLE wallets DROP CONSTRAINT ck_wallets_type;
ALTER TABLE wallets ADD CONSTRAINT ck_wallets_type CHECK (type IN ('CASH', 'BANK', 'EWALLET', 'CREDIT_CARD', 'SAVINGS'));
