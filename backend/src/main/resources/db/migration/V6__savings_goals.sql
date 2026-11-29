-- E05 Finance - Savings goals

CREATE TABLE savings_goals (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name          VARCHAR(80)    NOT NULL,
    target_amount NUMERIC(14, 2) NOT NULL CHECK (target_amount > 0),
    start_date    DATE           NOT NULL,
    deadline      DATE           NOT NULL,
    image_key     VARCHAR(500),
    achieved_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_savings_goals_user ON savings_goals (user_id);

-- Positive amount = contribution, negative amount = withdrawal.
CREATE TABLE goal_contributions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    goal_id     UUID           NOT NULL REFERENCES savings_goals (id) ON DELETE CASCADE,
    amount      NUMERIC(14, 2) NOT NULL CHECK (amount <> 0),
    note        VARCHAR(200),
    occurred_on DATE           NOT NULL,
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_goal_contributions_goal ON goal_contributions (goal_id, occurred_on DESC);
