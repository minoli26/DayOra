-- E03 Finance - Budgets & Alerts (+ the in-app notification store used for alerts and reminders)

CREATE TABLE budgets (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id UUID REFERENCES categories (id) ON DELETE CASCADE,  -- NULL = overall budget
    period      VARCHAR(10)    NOT NULL,
    amount      NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    rollover    BOOLEAN        NOT NULL DEFAULT FALSE,
    active      BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_budgets_period CHECK (period IN ('WEEKLY', 'MONTHLY'))
);
CREATE INDEX ix_budgets_user ON budgets (user_id);
-- E03-01: only one active budget per category (or overall) per period type.
CREATE UNIQUE INDEX uq_budgets_active ON budgets
    (user_id, COALESCE(category_id, '00000000-0000-0000-0000-000000000000'::uuid), period) WHERE active;

-- E03-03: each threshold alerts only once per budget period.
CREATE TABLE budget_alerts (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    budget_id    UUID        NOT NULL REFERENCES budgets (id) ON DELETE CASCADE,
    period_start DATE        NOT NULL,
    threshold    SMALLINT    NOT NULL CHECK (threshold IN (50, 80, 100)),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_budget_alerts UNIQUE (budget_id, period_start, threshold)
);

CREATE TABLE notifications (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(40)  NOT NULL,
    severity   VARCHAR(10)  NOT NULL DEFAULT 'INFO',
    title      VARCHAR(120) NOT NULL,
    message    VARCHAR(500) NOT NULL,
    link       VARCHAR(200),
    read_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_user ON notifications (user_id, created_at DESC);
