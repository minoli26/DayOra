-- E15 Work - projects, work tasks with subtasks and tags

CREATE TABLE projects (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    description TEXT,
    color       VARCHAR(9)   NOT NULL DEFAULT '#6366f1',
    deadline    DATE,
    archived    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_projects_user_name ON projects (user_id, lower(name));

-- A task with parent_id set is a subtask (one level deep). Deleting a project keeps its tasks (E15-02).
CREATE TABLE work_tasks (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    project_id       UUID REFERENCES projects (id) ON DELETE SET NULL,
    parent_id        UUID REFERENCES work_tasks (id) ON DELETE CASCADE,
    title            VARCHAR(150) NOT NULL,
    description      TEXT,
    priority         VARCHAR(8)   NOT NULL DEFAULT 'MEDIUM',
    status           VARCHAR(12)  NOT NULL DEFAULT 'TODO',
    due_at           TIMESTAMPTZ,
    estimate_minutes INTEGER CHECK (estimate_minutes > 0),
    important        BOOLEAN      NOT NULL DEFAULT FALSE,
    urgent           BOOLEAN,
    sort_order       INTEGER      NOT NULL DEFAULT 0,
    completed_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_work_tasks_user_status ON work_tasks (user_id, status, sort_order);
CREATE INDEX ix_work_tasks_project ON work_tasks (project_id);
CREATE INDEX ix_work_tasks_parent ON work_tasks (parent_id);

CREATE TABLE work_task_tags (
    task_id UUID        NOT NULL REFERENCES work_tasks (id) ON DELETE CASCADE,
    tag     VARCHAR(30) NOT NULL,
    PRIMARY KEY (task_id, tag)
);
CREATE INDEX ix_work_task_tags_tag ON work_task_tags (tag);
