-- E26 Life Balance Score

-- E26-02 custom weights, in percent; they always add up to 100
CREATE TABLE life_balance_settings (
    user_id      UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    financial    INT         NOT NULL DEFAULT 25 CHECK (financial BETWEEN 0 AND 100),
    productivity INT         NOT NULL DEFAULT 25 CHECK (productivity BETWEEN 0 AND 100),
    learning     INT         NOT NULL DEFAULT 25 CHECK (learning BETWEEN 0 AND 100),
    wellbeing    INT         NOT NULL DEFAULT 25 CHECK (wellbeing BETWEEN 0 AND 100),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (financial + productivity + learning + wellbeing = 100)
);

-- E26-03 one row per user and complete week (Monday); dimension scores are NULL when there was no data
CREATE TABLE life_balance_scores (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    week_start   DATE        NOT NULL,
    financial    INT CHECK (financial BETWEEN 0 AND 100),
    productivity INT CHECK (productivity BETWEEN 0 AND 100),
    learning     INT CHECK (learning BETWEEN 0 AND 100),
    wellbeing    INT CHECK (wellbeing BETWEEN 0 AND 100),
    score        INT CHECK (score BETWEEN 0 AND 100),  -- with the weights of the time it was calculated
    details      JSONB       NOT NULL DEFAULT '{}',    -- the week's inputs, to explain the score later
    computed_at  TIMESTAMPTZ NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, week_start)
);
