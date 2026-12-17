-- E08 Smart expense entry - the categories users picked when the suggestion was wrong (E08-04).
-- These rows are training data for the per-user classifier (E08-03).

CREATE TABLE smart_entry_corrections (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    input_text            VARCHAR(500) NOT NULL,
    predicted_category_id UUID REFERENCES categories (id) ON DELETE SET NULL,
    category_id           UUID         NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    source                VARCHAR(10)  NOT NULL CHECK (source IN ('TEXT', 'VOICE', 'RECEIPT')),
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_smart_entry_corrections_user ON smart_entry_corrections (user_id, created_at DESC);
