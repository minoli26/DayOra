-- E13 Study - flashcard decks, cards scheduled with SM-2, and review history

CREATE TABLE flashcard_decks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id   UUID REFERENCES study_modules (id) ON DELETE SET NULL,
    name        VARCHAR(120) NOT NULL,
    description TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_flashcard_decks_user ON flashcard_decks (user_id, module_id);

CREATE TABLE flashcards (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    deck_id          UUID          NOT NULL REFERENCES flashcard_decks (id) ON DELETE CASCADE,
    front            TEXT          NOT NULL,
    back             TEXT          NOT NULL,
    image_key        VARCHAR(500),
    ease_factor      NUMERIC(4, 2) NOT NULL DEFAULT 2.50 CHECK (ease_factor >= 1.30),
    interval_days    INT           NOT NULL DEFAULT 0 CHECK (interval_days >= 0),
    repetitions      INT           NOT NULL DEFAULT 0 CHECK (repetitions >= 0),
    due_date         DATE          NOT NULL,
    last_reviewed_at TIMESTAMPTZ,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_flashcards_deck_due ON flashcards (deck_id, due_date);
CREATE INDEX ix_flashcards_user_due ON flashcards (user_id, due_date);

CREATE TABLE flashcard_reviews (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    card_id       UUID          NOT NULL REFERENCES flashcards (id) ON DELETE CASCADE,
    rating        VARCHAR(5)    NOT NULL,
    interval_days INT           NOT NULL,
    ease_factor   NUMERIC(4, 2) NOT NULL,
    reviewed_at   TIMESTAMPTZ   NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_flashcard_reviews_card ON flashcard_reviews (card_id, reviewed_at);
