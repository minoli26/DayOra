-- E04 Finance - Recurring payments & recurring income

CREATE TABLE recurring_items (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name             VARCHAR(80)    NOT NULL,
    direction        VARCHAR(10)    NOT NULL,
    amount           NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    amount_type      VARCHAR(10)    NOT NULL DEFAULT 'FIXED',
    category_id      UUID REFERENCES categories (id) ON DELETE SET NULL,
    income_type      VARCHAR(20),
    wallet_id        UUID REFERENCES wallets (id) ON DELETE SET NULL,
    frequency        VARCHAR(10)    NOT NULL,
    due_day          SMALLINT       NOT NULL,
    due_month        SMALLINT,
    start_date       DATE           NOT NULL,
    end_date         DATE,
    reminder_offsets VARCHAR(40)    NOT NULL DEFAULT '3,1',
    active           BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_recurring_direction CHECK (direction IN ('EXPENSE', 'INCOME')),
    CONSTRAINT ck_recurring_amount_type CHECK (amount_type IN ('FIXED', 'ESTIMATED')),
    CONSTRAINT ck_recurring_frequency CHECK (frequency IN ('WEEKLY', 'MONTHLY', 'YEARLY')),
    CONSTRAINT ck_recurring_dates CHECK (end_date IS NULL OR end_date >= start_date)
);
CREATE INDEX ix_recurring_user ON recurring_items (user_id);

-- One generated bill / expected income per due date (E04-02, E04-05).
CREATE TABLE bill_instances (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    recurring_id   UUID           NOT NULL REFERENCES recurring_items (id) ON DELETE CASCADE,
    due_date       DATE           NOT NULL,
    amount         NUMERIC(14, 2) NOT NULL,
    status         VARCHAR(10)    NOT NULL DEFAULT 'PENDING',
    transaction_id UUID REFERENCES transactions (id) ON DELETE SET NULL,
    settled_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_bill_status CHECK (status IN ('PENDING', 'PAID', 'SKIPPED')),
    CONSTRAINT uq_bill_instance UNIQUE (recurring_id, due_date)
);
CREATE INDEX ix_bill_instances_user_due ON bill_instances (user_id, due_date);

-- E04-03: each reminder offset is sent once per bill.
CREATE TABLE bill_reminders (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instance_id UUID        NOT NULL REFERENCES bill_instances (id) ON DELETE CASCADE,
    offset_days SMALLINT    NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_bill_reminder UNIQUE (instance_id, offset_days)
);
