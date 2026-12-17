-- E14 Study - grade scale per user and final module results for GPA

CREATE TABLE grade_scale (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    letter     VARCHAR(4)    NOT NULL,
    min_mark   NUMERIC(5, 2) NOT NULL CHECK (min_mark BETWEEN 0 AND 100),
    points     NUMERIC(3, 2) NOT NULL CHECK (points BETWEEN 0 AND 4.5),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ux_grade_scale_letter UNIQUE (user_id, letter)
);

CREATE TABLE module_results (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id  UUID          NOT NULL UNIQUE REFERENCES study_modules (id) ON DELETE CASCADE,
    letter     VARCHAR(4)    NOT NULL,
    points     NUMERIC(3, 2) NOT NULL,
    mark       NUMERIC(5, 2),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_module_results_user ON module_results (user_id);
