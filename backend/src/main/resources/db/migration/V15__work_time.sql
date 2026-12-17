-- E16 Work - meetings, recurring shifts, time entries and the weekly workload limit

CREATE TABLE meetings (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    project_id       UUID REFERENCES projects (id) ON DELETE SET NULL,
    title            VARCHAR(150) NOT NULL,
    starts_at        TIMESTAMPTZ  NOT NULL,
    ends_at          TIMESTAMPTZ  NOT NULL,
    location         VARCHAR(150),
    link             VARCHAR(500),
    notes            TEXT,
    reminder_minutes INTEGER CHECK (reminder_minutes BETWEEN 0 AND 10080),
    reminded_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (ends_at > starts_at)
);
CREATE INDEX ix_meetings_user_start ON meetings (user_id, starts_at);
CREATE INDEX ix_meetings_reminder_due ON meetings (starts_at) WHERE reminder_minutes IS NOT NULL AND reminded_at IS NULL;

-- days_mask: bit 0 = Monday ... bit 6 = Sunday (E16-02).
CREATE TABLE work_shifts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title      VARCHAR(100) NOT NULL,
    days_mask  SMALLINT     NOT NULL CHECK (days_mask BETWEEN 1 AND 127),
    start_time TIME         NOT NULL,
    end_time   TIME         NOT NULL,
    from_date  DATE         NOT NULL,
    to_date    DATE,
    location   VARCHAR(150),
    fixed      BOOLEAN      NOT NULL DEFAULT TRUE,
    color      VARCHAR(9)   NOT NULL DEFAULT '#d97706',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (end_time > start_time),
    CHECK (to_date IS NULL OR to_date >= from_date)
);
CREATE INDEX ix_work_shifts_user ON work_shifts (user_id);

CREATE TABLE time_entries (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    task_id     UUID REFERENCES work_tasks (id) ON DELETE SET NULL,
    project_id  UUID REFERENCES projects (id) ON DELETE SET NULL,
    description VARCHAR(200),
    started_at  TIMESTAMPTZ NOT NULL,
    ended_at    TIMESTAMPTZ,
    source      VARCHAR(8)  NOT NULL DEFAULT 'TIMER',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (ended_at IS NULL OR ended_at > started_at)
);
CREATE INDEX ix_time_entries_user_start ON time_entries (user_id, started_at);
CREATE INDEX ix_time_entries_task ON time_entries (task_id);
-- Only one timer can run per user (E16-03).
CREATE UNIQUE INDEX ux_time_entries_running ON time_entries (user_id) WHERE ended_at IS NULL;

CREATE TABLE workload_settings (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID        NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    weekly_limit_hours INTEGER     NOT NULL DEFAULT 60 CHECK (weekly_limit_hours BETWEEN 5 AND 120),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
