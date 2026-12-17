-- E10 Study - assignments, status history, subtasks, exams and exam topics

CREATE TABLE assignments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id    UUID          NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    title        VARCHAR(150)  NOT NULL,
    description  TEXT,
    due_at       TIMESTAMPTZ   NOT NULL,
    weight       NUMERIC(5, 2) NOT NULL DEFAULT 0 CHECK (weight BETWEEN 0 AND 100),
    effort_hours NUMERIC(5, 1) CHECK (effort_hours >= 0),
    difficulty   SMALLINT      NOT NULL DEFAULT 3 CHECK (difficulty BETWEEN 1 AND 5),
    status       VARCHAR(12)   NOT NULL DEFAULT 'NOT_STARTED',
    submitted_at TIMESTAMPTZ,
    marks        NUMERIC(6, 2),
    max_marks    NUMERIC(6, 2) NOT NULL DEFAULT 100 CHECK (max_marks > 0),
    feedback     TEXT,
    graded_at    TIMESTAMPTZ,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_assignments_user_due ON assignments (user_id, due_at);
CREATE INDEX ix_assignments_module ON assignments (module_id);

-- Every status change is kept (E10-02).
CREATE TABLE assignment_status_log (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    assignment_id UUID        NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    from_status   VARCHAR(12),
    to_status     VARCHAR(12) NOT NULL,
    changed_at    TIMESTAMPTZ NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_assignment_status_log ON assignment_status_log (assignment_id, changed_at);

CREATE TABLE assignment_subtasks (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    assignment_id UUID         NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    done          BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order    INT          NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_assignment_subtasks ON assignment_subtasks (assignment_id, sort_order);

CREATE TABLE exams (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id        UUID          NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    title            VARCHAR(150)  NOT NULL,
    exam_type        VARCHAR(12)   NOT NULL DEFAULT 'FINAL',
    starts_at        TIMESTAMPTZ   NOT NULL,
    duration_minutes INT           NOT NULL DEFAULT 120 CHECK (duration_minutes > 0),
    venue            VARCHAR(120),
    weight           NUMERIC(5, 2) NOT NULL DEFAULT 0 CHECK (weight BETWEEN 0 AND 100),
    marks            NUMERIC(6, 2),
    max_marks        NUMERIC(6, 2) NOT NULL DEFAULT 100 CHECK (max_marks > 0),
    notes            TEXT,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_exams_user_start ON exams (user_id, starts_at);
CREATE INDEX ix_exams_module ON exams (module_id);

CREATE TABLE exam_topics (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    exam_id    UUID         NOT NULL REFERENCES exams (id) ON DELETE CASCADE,
    title      VARCHAR(200) NOT NULL,
    covered    BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_exam_topics ON exam_topics (exam_id, sort_order);
