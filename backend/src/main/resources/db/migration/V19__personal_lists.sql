-- Personal area: users add their own lists (books to read, packing list, gift ideas...) next to the built-in ones.
CREATE TABLE personal_lists (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(60) NOT NULL,
    icon       VARCHAR(30) NOT NULL DEFAULT 'list',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_personal_lists_user ON personal_lists (user_id);

CREATE TABLE personal_list_items (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    list_id    UUID         NOT NULL REFERENCES personal_lists (id) ON DELETE CASCADE,
    text       VARCHAR(200) NOT NULL,
    note       VARCHAR(500),
    done       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_personal_list_items_list ON personal_list_items (list_id, done);
