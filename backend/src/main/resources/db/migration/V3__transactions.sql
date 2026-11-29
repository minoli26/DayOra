-- E02 Finance - Transactions, categories, wallets, quick-add favourites, receipts

CREATE TABLE wallets (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name            VARCHAR(60)   NOT NULL,
    type            VARCHAR(20)   NOT NULL,
    opening_balance NUMERIC(14, 2) NOT NULL DEFAULT 0,
    archived        BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_wallets_type CHECK (type IN ('CASH', 'BANK', 'EWALLET'))
);
CREATE INDEX ix_wallets_user ON wallets (user_id);

-- Two-level category tree (category -> sub-category) per user.
CREATE TABLE categories (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    parent_id  UUID REFERENCES categories (id) ON DELETE CASCADE,
    name       VARCHAR(60) NOT NULL,
    icon       VARCHAR(40) NOT NULL DEFAULT 'circle',
    color      VARCHAR(9)  NOT NULL DEFAULT '#64748b',
    hidden     BOOLEAN     NOT NULL DEFAULT FALSE,
    system     BOOLEAN     NOT NULL DEFAULT FALSE,
    sort_order INT         NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_categories_user ON categories (user_id);
CREATE UNIQUE INDEX uq_categories_name ON categories
    (user_id, COALESCE(parent_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(name));

CREATE TABLE transactions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type           VARCHAR(10)    NOT NULL,
    amount         NUMERIC(14, 2) NOT NULL,
    wallet_id      UUID           NOT NULL REFERENCES wallets (id),
    to_wallet_id   UUID REFERENCES wallets (id),
    category_id    UUID REFERENCES categories (id),
    payment_method VARCHAR(20)    NOT NULL DEFAULT 'CASH',
    income_type    VARCHAR(20),
    occurred_at    TIMESTAMPTZ    NOT NULL,
    note           VARCHAR(500),
    merchant       VARCHAR(120),
    receipt_key    VARCHAR(500),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_tx_type CHECK (type IN ('EXPENSE', 'INCOME', 'TRANSFER')),
    CONSTRAINT ck_tx_amount CHECK (amount > 0),
    CONSTRAINT ck_tx_expense_category CHECK (type <> 'EXPENSE' OR category_id IS NOT NULL),
    CONSTRAINT ck_tx_income_type CHECK (type <> 'INCOME' OR income_type IS NOT NULL),
    CONSTRAINT ck_tx_transfer CHECK (type <> 'TRANSFER' OR (to_wallet_id IS NOT NULL AND to_wallet_id <> wallet_id))
);
-- NFR performance: every list / report query filters by user and date.
CREATE INDEX ix_tx_user_occurred ON transactions (user_id, occurred_at DESC);
CREATE INDEX ix_tx_user_category ON transactions (user_id, category_id);
CREATE INDEX ix_tx_wallet ON transactions (wallet_id);

CREATE TABLE favourites (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    label          VARCHAR(60)    NOT NULL,
    amount         NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    category_id    UUID           NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    wallet_id      UUID REFERENCES wallets (id) ON DELETE SET NULL,
    payment_method VARCHAR(20)    NOT NULL DEFAULT 'CASH',
    note           VARCHAR(500),
    use_count      INT            NOT NULL DEFAULT 0,
    last_used_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_favourites_user ON favourites (user_id);
