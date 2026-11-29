-- E00-04 Baseline migration.
-- Each epic adds its own versioned migration (V2 auth, V3 transactions, V4 budgets, ...), so the schema is
-- built up in the same order as the features are merged. Never edit a migration that has already run.

CREATE EXTENSION IF NOT EXISTS pgcrypto;  -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS vector;    -- pgvector, used by StudyFlow RAG (E12)
