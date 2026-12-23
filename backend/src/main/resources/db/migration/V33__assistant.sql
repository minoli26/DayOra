-- E27 Conversational AI assistant

-- E27-02 the conversation, kept so the chat survives a reload; only the last few turns are sent to the model
CREATE TABLE assistant_messages (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role       VARCHAR(10) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content    TEXT        NOT NULL,
    source     VARCHAR(10) CHECK (source IN ('AI', 'RULES', 'CACHE', 'LIMIT')),
    tools      JSONB       NOT NULL DEFAULT '[]',   -- names of the tools used for this answer, shown to the user
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_assistant_messages_user ON assistant_messages (user_id, created_at);

-- E27-03 changes the assistant proposes; nothing is written before the user confirms
CREATE TABLE assistant_actions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    message_id UUID         REFERENCES assistant_messages (id) ON DELETE CASCADE,
    kind       VARCHAR(20)  NOT NULL CHECK (kind IN ('ADD_EXPENSE', 'ADD_TASK')),
    payload    JSONB        NOT NULL,
    summary    VARCHAR(300) NOT NULL,
    status     VARCHAR(12)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'DONE', 'CANCELLED')),
    result_id  UUID,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    decided_at TIMESTAMPTZ
);
CREATE INDEX idx_assistant_actions_user ON assistant_actions (user_id, status);

-- E27-06 AI cost control for every AI feature: requests per user and day, and reusable answers
CREATE TABLE ai_usage (
    user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    day      DATE NOT NULL,
    requests INT  NOT NULL DEFAULT 0,
    cached   INT  NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, day)
);

CREATE TABLE ai_cache (
    key        VARCHAR(64) PRIMARY KEY,               -- SHA-256 of user, purpose, model and prompt
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    reply      TEXT        NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_ai_cache_expiry ON ai_cache (expires_at);
