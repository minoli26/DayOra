-- E12 Lecture materials and AI quizzes (retrieval-augmented generation)

-- E12-02 one row per material: where its text extraction stands
CREATE TABLE material_indexes (
    material_id UUID PRIMARY KEY REFERENCES lecture_materials (id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status      VARCHAR(10) NOT NULL CHECK (status IN ('PENDING', 'INDEXING', 'READY', 'EMPTY', 'FAILED')),
    pages       INT         NOT NULL DEFAULT 0,
    chunks      INT         NOT NULL DEFAULT 0,
    error       VARCHAR(300),
    indexed_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_material_indexes_user ON material_indexes (user_id);

-- E12-02 / E12-03 pieces of about 500 tokens with their page numbers and a vector embedding (pgvector)
CREATE TABLE document_chunks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    material_id UUID        NOT NULL REFERENCES lecture_materials (id) ON DELETE CASCADE,
    module_id   UUID        NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    seq         INT         NOT NULL,
    page_from   INT         NOT NULL,
    page_to     INT         NOT NULL,
    content     TEXT        NOT NULL,
    token_count INT         NOT NULL,
    embedding   vector(384) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (material_id, seq)
);
CREATE INDEX ix_document_chunks_scope ON document_chunks (user_id, module_id);
-- approximate nearest neighbour search by cosine distance
CREATE INDEX ix_document_chunks_embedding ON document_chunks USING hnsw (embedding vector_cosine_ops);

-- E12-04 generated quizzes
CREATE TABLE quizzes (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    module_id      UUID         NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    title          VARCHAR(150) NOT NULL,
    topic          VARCHAR(200),
    difficulty     VARCHAR(6)   NOT NULL CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    generated_by   VARCHAR(5)   NOT NULL CHECK (generated_by IN ('AI', 'LOCAL', 'MIXED')),
    question_count INT          NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_quizzes_user_module ON quizzes (user_id, module_id, created_at DESC);

CREATE TABLE quiz_questions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    quiz_id       UUID         NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    seq           INT          NOT NULL,
    kind          VARCHAR(5)   NOT NULL CHECK (kind IN ('MCQ', 'SHORT')),
    prompt        TEXT         NOT NULL,
    options       JSONB,
    correct_index INT CHECK (correct_index BETWEEN 0 AND 3),
    answer        TEXT         NOT NULL,
    explanation   TEXT,
    topic         VARCHAR(200) NOT NULL,
    -- E12-04 each question keeps its source; the chunk goes when its file is re-indexed, the page stays
    chunk_id      UUID REFERENCES document_chunks (id) ON DELETE SET NULL,
    material_id   UUID REFERENCES lecture_materials (id) ON DELETE SET NULL,
    source_title  VARCHAR(150),
    page          INT,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK ((kind = 'MCQ') = (options IS NOT NULL AND correct_index IS NOT NULL))
);
CREATE INDEX ix_quiz_questions_quiz ON quiz_questions (quiz_id, seq);

-- E12-05 quiz history
CREATE TABLE quiz_attempts (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    quiz_id      UUID          NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    module_id    UUID          NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    correct      INT           NOT NULL,
    total        INT           NOT NULL CHECK (total > 0),
    score        NUMERIC(5, 2) NOT NULL CHECK (score BETWEEN 0 AND 100),
    completed_at TIMESTAMPTZ   NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_quiz_attempts_user ON quiz_attempts (user_id, completed_at DESC);
CREATE INDEX ix_quiz_attempts_module ON quiz_attempts (user_id, module_id, completed_at DESC);

-- E12-05 / E12-06 every answer; weak topics are worked out from these
CREATE TABLE quiz_answers (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    attempt_id   UUID        NOT NULL REFERENCES quiz_attempts (id) ON DELETE CASCADE,
    question_id  UUID        NOT NULL REFERENCES quiz_questions (id) ON DELETE CASCADE,
    given        TEXT,
    choice_index INT,
    correct      BOOLEAN     NOT NULL,
    marked_by    VARCHAR(8)  NOT NULL CHECK (marked_by IN ('AUTO', 'SELF', 'AI', 'KEYWORDS')),
    feedback     TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_quiz_answers_attempt ON quiz_answers (attempt_id);
CREATE INDEX ix_quiz_answers_user ON quiz_answers (user_id, question_id);
