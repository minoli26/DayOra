-- E12 Study - lecture materials (files live in S3; this table keeps the metadata)

CREATE TABLE lecture_materials (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id    UUID         NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    title        VARCHAR(150) NOT NULL,
    kind         VARCHAR(10)  NOT NULL,
    file_key     VARCHAR(500) NOT NULL UNIQUE,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    size_bytes   BIGINT       NOT NULL CHECK (size_bytes > 0),
    week_no      SMALLINT CHECK (week_no BETWEEN 1 AND 52),
    notes        TEXT,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_lecture_materials_module ON lecture_materials (user_id, module_id, week_no);
