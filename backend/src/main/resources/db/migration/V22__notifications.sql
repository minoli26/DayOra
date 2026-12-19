-- E19 Clock, alarms, reminders and notifications.
ALTER TABLE notifications ADD COLUMN source_type VARCHAR(30);
ALTER TABLE notifications ADD COLUMN source_id UUID;
CREATE INDEX ix_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;

-- Quiet hours; NULL start/end means "use my sleep window from the profile".
CREATE TABLE notification_preferences (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    quiet_enabled   BOOLEAN     NOT NULL DEFAULT TRUE,
    quiet_start     TIME,
    quiet_end       TIME,
    daily_summary   BOOLEAN     NOT NULL DEFAULT FALSE,
    summary_time    TIME        NOT NULL DEFAULT '07:00',
    last_summary_on DATE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE notification_type_settings (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(40) NOT NULL,
    enabled    BOOLEAN     NOT NULL,
    push       BOOLEAN     NOT NULL,
    email      BOOLEAN     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_notification_type_setting UNIQUE (user_id, type)
);

-- A reminder belongs to a calendar item (any task, event, deadline or bill). fire_at is the next time it fires;
-- NULL = nothing to wait for (done, or the item disappeared).
CREATE TABLE reminders (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_id        VARCHAR(80)  NOT NULL,
    title          VARCHAR(150) NOT NULL,
    offset_minutes INTEGER      NOT NULL CHECK (offset_minutes BETWEEN 0 AND 43200),
    event_at       TIMESTAMPTZ  NOT NULL,
    fire_at        TIMESTAMPTZ,
    last_event_at  TIMESTAMPTZ,
    snoozed_until  TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_reminder UNIQUE (user_id, item_id, offset_minutes)
);
CREATE INDEX ix_reminders_fire ON reminders (fire_at) WHERE fire_at IS NOT NULL;
CREATE INDEX ix_reminders_snooze ON reminders (snoozed_until) WHERE snoozed_until IS NOT NULL;

CREATE TABLE alarms (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    label         VARCHAR(80) NOT NULL,
    alarm_time    TIME        NOT NULL,
    days_mask     SMALLINT    NOT NULL DEFAULT 0 CHECK (days_mask BETWEEN 0 AND 127),
    sound         VARCHAR(20) NOT NULL DEFAULT 'CLASSIC',
    urgent        BOOLEAN     NOT NULL DEFAULT TRUE,
    enabled       BOOLEAN     NOT NULL DEFAULT TRUE,
    next_at       TIMESTAMPTZ,
    snoozed_until TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_alarms_next ON alarms (next_at) WHERE next_at IS NOT NULL;
CREATE INDEX ix_alarms_user ON alarms (user_id);

CREATE TABLE push_subscriptions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    endpoint   VARCHAR(700) NOT NULL UNIQUE,
    p256dh     VARCHAR(100) NOT NULL,
    auth       VARCHAR(40)  NOT NULL,
    device     VARCHAR(120),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_push_subscriptions_user ON push_subscriptions (user_id);

-- VAPID key pair generated on first start when none is configured through the environment (single row).
CREATE TABLE push_server_keys (
    id          SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    public_key  VARCHAR(100) NOT NULL,
    private_key VARCHAR(60)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
