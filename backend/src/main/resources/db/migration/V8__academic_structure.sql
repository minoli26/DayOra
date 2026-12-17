-- E09 Study - academic structure: semesters, modules and the weekly lecture timetable

CREATE TABLE semesters (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(80) NOT NULL,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT FALSE,
    archived   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_semester_dates CHECK (end_date > start_date)
);
CREATE INDEX ix_semesters_user ON semesters (user_id, start_date DESC);
-- Only one active semester per user (E09-01).
CREATE UNIQUE INDEX ux_semesters_one_active ON semesters (user_id) WHERE active;

CREATE TABLE study_modules (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    semester_id UUID         NOT NULL REFERENCES semesters (id) ON DELETE CASCADE,
    code        VARCHAR(20)  NOT NULL,
    name        VARCHAR(120) NOT NULL,
    credits     NUMERIC(4, 1) NOT NULL CHECK (credits >= 0),
    lecturer    VARCHAR(120),
    color       VARCHAR(9)   NOT NULL DEFAULT '#6366f1',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_module_code UNIQUE (semester_id, code)
);
CREATE INDEX ix_study_modules_user ON study_modules (user_id, semester_id);

-- A weekly slot; it repeats every week between the semester start and end dates (E09-03).
CREATE TABLE lecture_slots (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id   UUID         NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    day_of_week SMALLINT     NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  TIME         NOT NULL,
    end_time    TIME         NOT NULL,
    type        VARCHAR(12)  NOT NULL DEFAULT 'LECTURE',
    venue       VARCHAR(120),
    link        VARCHAR(500),
    fixed       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_slot_times CHECK (end_time > start_time)
);
CREATE INDEX ix_lecture_slots_module ON lecture_slots (module_id);
CREATE INDEX ix_lecture_slots_user ON lecture_slots (user_id, day_of_week);
