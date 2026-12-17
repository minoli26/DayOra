-- E11 Study - planned study sessions and study logs (timer or manual)

CREATE TABLE study_sessions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id       UUID         NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    assignment_id   UUID REFERENCES assignments (id) ON DELETE SET NULL,
    title           VARCHAR(150) NOT NULL,
    planned_start   TIMESTAMPTZ  NOT NULL,
    planned_minutes INT          NOT NULL CHECK (planned_minutes BETWEEN 5 AND 720),
    status          VARCHAR(10)  NOT NULL DEFAULT 'PLANNED',
    notes           TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_study_sessions_user_start ON study_sessions (user_id, planned_start);

CREATE TABLE study_logs (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id        UUID        NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    session_id       UUID REFERENCES study_sessions (id) ON DELETE SET NULL,
    assignment_id    UUID REFERENCES assignments (id) ON DELETE SET NULL,
    started_at       TIMESTAMPTZ NOT NULL,
    duration_minutes INT         NOT NULL CHECK (duration_minutes BETWEEN 1 AND 720),
    source           VARCHAR(10) NOT NULL DEFAULT 'MANUAL',
    pomodoros        INT         NOT NULL DEFAULT 0 CHECK (pomodoros >= 0),
    focus_rating     SMALLINT CHECK (focus_rating BETWEEN 1 AND 5),
    notes            TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_study_logs_user_start ON study_logs (user_id, started_at);
CREATE INDEX ix_study_logs_module ON study_logs (module_id);
