-- E06 Finance - Shared expenses with roommates

CREATE TABLE expense_groups (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(80) NOT NULL,
    created_by UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- A member row exists from the moment someone is invited (by email). user_id is filled once the email
-- belongs to an account.
CREATE TABLE group_members (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id      UUID         NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    user_id       UUID REFERENCES users (id) ON DELETE CASCADE,
    invited_email VARCHAR(255) NOT NULL,
    status        VARCHAR(10)  NOT NULL,
    invited_by    UUID REFERENCES users (id) ON DELETE SET NULL,
    joined_at     TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_group_member_status CHECK (status IN ('INVITED', 'ACTIVE', 'LEFT', 'DECLINED')),
    CONSTRAINT uq_group_member_email UNIQUE (group_id, invited_email)
);
CREATE INDEX ix_group_members_user ON group_members (user_id);
CREATE INDEX ix_group_members_email ON group_members (invited_email);

CREATE TABLE shared_expenses (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id     UUID           NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    paid_by      UUID           NOT NULL REFERENCES users (id),
    description  VARCHAR(120)   NOT NULL,
    amount       NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    expense_date DATE           NOT NULL,
    split_type   VARCHAR(10)    NOT NULL,
    created_by   UUID           NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_shared_split CHECK (split_type IN ('EQUAL', 'AMOUNT', 'PERCENT'))
);
CREATE INDEX ix_shared_expenses_group ON shared_expenses (group_id, expense_date DESC);

CREATE TABLE shared_expense_shares (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shared_expense_id UUID           NOT NULL REFERENCES shared_expenses (id) ON DELETE CASCADE,
    user_id           UUID           NOT NULL REFERENCES users (id),
    share_amount      NUMERIC(14, 2) NOT NULL CHECK (share_amount >= 0),
    percent           NUMERIC(5, 2),
    transaction_id    UUID REFERENCES transactions (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_share_user UNIQUE (shared_expense_id, user_id)
);

CREATE TABLE settlements (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id   UUID           NOT NULL REFERENCES expense_groups (id) ON DELETE CASCADE,
    from_user  UUID           NOT NULL REFERENCES users (id),
    to_user    UUID           NOT NULL REFERENCES users (id),
    amount     NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    settled_on DATE           NOT NULL,
    note       VARCHAR(200),
    created_by UUID           NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_settlement_users CHECK (from_user <> to_user)
);
CREATE INDEX ix_settlements_group ON settlements (group_id);
