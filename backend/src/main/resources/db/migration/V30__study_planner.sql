-- E24 Auto study scheduler: planner preferences, proposed and accepted study blocks, deadline risk insight

-- E24-03 preferences of the scheduler (one row per user, created with defaults on first use)
CREATE TABLE planner_settings (
    user_id              UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    preferred_windows    VARCHAR(60) NOT NULL DEFAULT 'EVENING',  -- comma separated MORNING,AFTERNOON,EVENING,NIGHT
    max_minutes_per_day  INT         NOT NULL DEFAULT 180 CHECK (max_minutes_per_day BETWEEN 30 AND 720),
    block_minutes        INT         NOT NULL DEFAULT 60 CHECK (block_minutes BETWEEN 25 AND 180),
    break_minutes        INT         NOT NULL DEFAULT 15 CHECK (break_minutes BETWEEN 0 AND 60),
    horizon_days         INT         NOT NULL DEFAULT 7 CHECK (horizon_days BETWEEN 1 AND 28),
    include_weekends     BOOLEAN     NOT NULL DEFAULT TRUE,
    auto_replan          BOOLEAN     NOT NULL DEFAULT TRUE,
    last_replan_at       TIMESTAMPTZ,
    last_replan_reason   VARCHAR(200),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- E24-02 / E24-04 one block of study time. PROPOSED blocks are a preview; accepting one creates a study session.
CREATE TABLE study_plan_blocks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_type   VARCHAR(12)  NOT NULL CHECK (item_type IN ('ASSIGNMENT', 'EXAM')),
    item_id     UUID         NOT NULL,
    module_id   UUID         NOT NULL REFERENCES study_modules (id) ON DELETE CASCADE,
    title       VARCHAR(150) NOT NULL,
    start_at    TIMESTAMPTZ  NOT NULL,
    end_at      TIMESTAMPTZ  NOT NULL,
    status      VARCHAR(10)  NOT NULL CHECK (status IN ('PROPOSED', 'ACCEPTED', 'MISSED')),
    locked      BOOLEAN      NOT NULL DEFAULT FALSE,
    session_id  UUID REFERENCES study_sessions (id) ON DELETE SET NULL,
    priority    NUMERIC(5, 1) NOT NULL,
    penalty     NUMERIC(7, 2) NOT NULL DEFAULT 0,
    reason      VARCHAR(300),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (end_at > start_at),
    CHECK (NOT locked OR status = 'ACCEPTED')
);
CREATE INDEX ix_study_plan_blocks_user_start ON study_plan_blocks (user_id, start_at);
CREATE INDEX ix_study_plan_blocks_item ON study_plan_blocks (user_id, item_type, item_id);

-- E24-06 deadline risk: more study is needed than there is free time before the deadline
INSERT INTO insight_rules (code, type, name, description, fact_source, condition, params, severity, critical_when,
                           title_template, message_template, reason_template, action_kind, action_label, action_link)
VALUES ('DEADLINE_RISK', 'DEADLINE', 'Deadline at risk',
        'An assignment or exam needs more study hours than you have free before it is due.',
        'STUDY_RISK', 'risk >= #minRisk && neededHours >= #minHours', '{"days": 21, "minRisk": 0.8, "minHours": 1}',
        'WARNING', 'risk >= 1.2',
        '{title} may not get done in time',
        'It needs about {neededHours} more hours but you only have {freeHours} free hours before {dueDate|date}. Add {extraBlocks} extra study blocks now, or ask for an extension early.',
        'Remaining work {neededHours} h (effort {effortHours} h, {progress|percent} done), {plannedHours} h already planned, {freeHours} h of free time in {daysLeft|days}.',
        'OPEN', 'Plan study time', '/planner');
