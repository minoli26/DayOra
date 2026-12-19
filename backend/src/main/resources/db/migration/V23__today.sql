-- E20 Today dashboard: tasks the user pinned to the top of "Top priorities"
CREATE TABLE today_pins (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_id    VARCHAR(80) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_today_pins UNIQUE (user_id, item_id)
);
