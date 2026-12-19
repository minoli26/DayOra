-- E18 Unified calendar: the user's own events (with an optional RRULE), per-occurrence exceptions,
-- calendar filters, and a log of conflicts already notified so the nightly scan does not repeat itself.
CREATE TABLE calendar_events (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      VARCHAR(120) NOT NULL,
    notes      VARCHAR(1000),
    location   VARCHAR(200),
    start_at   TIMESTAMPTZ  NOT NULL,
    end_at     TIMESTAMPTZ  NOT NULL,
    all_day    BOOLEAN      NOT NULL DEFAULT FALSE,
    category   VARCHAR(20)  NOT NULL DEFAULT 'OTHER',
    color      VARCHAR(9),
    recurrence VARCHAR(200),
    fixed      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_calendar_events_range CHECK (end_at >= start_at),
    CONSTRAINT ck_calendar_events_category CHECK (category IN ('STUDY', 'WORK', 'PERSONAL', 'FINANCE', 'OTHER'))
);
CREATE INDEX ix_calendar_events_user_start ON calendar_events (user_id, start_at);

CREATE TABLE calendar_event_exceptions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_id        UUID        NOT NULL REFERENCES calendar_events (id) ON DELETE CASCADE,
    occurrence_date DATE        NOT NULL,
    cancelled       BOOLEAN     NOT NULL DEFAULT FALSE,
    new_start       TIMESTAMPTZ,
    new_end         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_calendar_event_exception UNIQUE (event_id, occurrence_date)
);

CREATE TABLE calendar_preferences (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID          NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    hidden_types   VARCHAR(300)  NOT NULL DEFAULT '',
    hidden_modules VARCHAR(2000) NOT NULL DEFAULT '',
    default_view   VARCHAR(30)   NOT NULL DEFAULT 'timeGridWeek',
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE calendar_conflict_alerts (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    pair_key    VARCHAR(200) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_calendar_conflict_alert UNIQUE (user_id, pair_key)
);
