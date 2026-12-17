-- E17 Personal - to-dos, routines with steps, habits with check-ins, shopping list

CREATE TABLE personal_tasks (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title            VARCHAR(150) NOT NULL,
    notes            TEXT,
    category         VARCHAR(10)  NOT NULL DEFAULT 'OTHER',
    due_date         DATE,
    due_time         TIME,
    reminder_minutes INTEGER CHECK (reminder_minutes BETWEEN 0 AND 10080),
    reminded_at      TIMESTAMPTZ,
    estimate_minutes INTEGER CHECK (estimate_minutes BETWEEN 1 AND 1440),
    done             BOOLEAN      NOT NULL DEFAULT FALSE,
    completed_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (due_time IS NULL OR due_date IS NOT NULL),
    CHECK (reminder_minutes IS NULL OR due_date IS NOT NULL)
);
CREATE INDEX ix_personal_tasks_user_due ON personal_tasks (user_id, done, due_date);
CREATE INDEX ix_personal_tasks_reminder ON personal_tasks (due_date) WHERE reminder_minutes IS NOT NULL AND reminded_at IS NULL AND NOT done;

-- days_mask: bit 0 = Monday ... bit 6 = Sunday.
CREATE TABLE routines (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    time_of_day VARCHAR(10)  NOT NULL DEFAULT 'MORNING',
    days_mask   SMALLINT     NOT NULL CHECK (days_mask BETWEEN 1 AND 127),
    duration_minutes INTEGER NOT NULL DEFAULT 15 CHECK (duration_minutes BETWEEN 1 AND 600),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_routines_user ON routines (user_id);

CREATE TABLE routine_steps (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    routine_id UUID         NOT NULL REFERENCES routines (id) ON DELETE CASCADE,
    title      VARCHAR(120) NOT NULL,
    sort_order INTEGER      NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_routine_steps_routine ON routine_steps (routine_id, sort_order);

-- One instance per routine per scheduled day, created by the daily job or on first view (E17-03).
CREATE TABLE routine_instances (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    routine_id   UUID        NOT NULL REFERENCES routines (id) ON DELETE CASCADE,
    date         DATE        NOT NULL,
    completed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (routine_id, date)
);
CREATE INDEX ix_routine_instances_user_date ON routine_instances (user_id, date);

CREATE TABLE routine_step_checks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    instance_id UUID        NOT NULL REFERENCES routine_instances (id) ON DELETE CASCADE,
    step_id     UUID        NOT NULL REFERENCES routine_steps (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (instance_id, step_id)
);

CREATE TABLE habits (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name            VARCHAR(80) NOT NULL,
    color           VARCHAR(9)  NOT NULL DEFAULT '#10b981',
    target_per_week SMALLINT    NOT NULL DEFAULT 7 CHECK (target_per_week BETWEEN 1 AND 7),
    archived        BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_habits_user ON habits (user_id);

CREATE TABLE habit_checkins (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    habit_id   UUID        NOT NULL REFERENCES habits (id) ON DELETE CASCADE,
    date       DATE        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (habit_id, date)
);

-- A bought item can point at the expense it created (E17-05).
CREATE TABLE shopping_items (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name            VARCHAR(100)   NOT NULL,
    quantity        VARCHAR(30),
    kind            VARCHAR(14)    NOT NULL DEFAULT 'OTHER',
    estimated_price NUMERIC(12, 2) CHECK (estimated_price >= 0),
    bought          BOOLEAN        NOT NULL DEFAULT FALSE,
    bought_at       TIMESTAMPTZ,
    price           NUMERIC(12, 2) CHECK (price > 0),
    transaction_id  UUID REFERENCES transactions (id) ON DELETE SET NULL,
    category_name   VARCHAR(60),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_shopping_items_user ON shopping_items (user_id, bought);
