-- Every deleted transaction is looked up in the tables that point to it, and a deleted wallet in the transfers.
-- Without these indexes PostgreSQL read those tables completely each time: deleting an account with 5,000
-- transactions took 6.8 s with 24,000 bills in the database, and 0.2 s with them. Partial, because most rows are null.
create index ix_bill_instances_transaction on bill_instances (transaction_id) where transaction_id is not null;
create index ix_shopping_items_transaction on shopping_items (transaction_id) where transaction_id is not null;
create index ix_shares_transaction on shared_expense_shares (transaction_id) where transaction_id is not null;
create index ix_tx_to_wallet on transactions (to_wallet_id) where to_wallet_id is not null;
