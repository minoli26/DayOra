-- E28 Offline changes: one row per client-generated id, so a change that is sent twice is applied once
CREATE TABLE sync_receipts (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    client_id      UUID        NOT NULL,
    outcome        VARCHAR(20) NOT NULL,
    transaction_id UUID, -- no foreign key: the transaction may be deleted later
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_sync_receipts UNIQUE (user_id, client_id)
);
CREATE INDEX ix_sync_receipts_created ON sync_receipts (created_at);
