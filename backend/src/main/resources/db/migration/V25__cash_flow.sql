-- E22 Safe-to-spend and cash-flow forecast
CREATE TABLE cash_flow_settings (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID           NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    buffer           NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (buffer >= 0),
    smoothing_factor NUMERIC(3, 2)  NOT NULL DEFAULT 0.30 CHECK (smoothing_factor BETWEEN 0.05 AND 0.95),
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT now()
);

-- Savings goals whose money the user does not want to keep out of safe-to-spend
CREATE TABLE cash_flow_excluded_goals (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    goal_id    UUID        NOT NULL UNIQUE REFERENCES savings_goals (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO insight_rules (code, type, name, description, fact_source, condition, params, severity, critical_when,
                           title_template, message_template, reason_template, action_kind, action_label, action_link)
VALUES ('CASH_SHORTAGE', 'CASHFLOW', 'Money runs out before the next income',
        'The forecast drops below zero, but spending less can still prevent it.',
        'CASHFLOW', 'shortBy > 0 && dailyLimit > 0', '{}', 'WARNING', 'daysUntil <= 3',
        'You will be {shortBy|money} short on {shortDate|date}',
        'Keep everyday spending to {dailyLimit|money} a day until {untilDate|date} and your money lasts.',
        'You have {balance|money} now, bills of {bills|money} are coming up, and you usually spend about {usualDaily|money} a day.',
        'OPEN', 'See forecast', '/safe-to-spend'),
       ('CASH_SHORTAGE_BILLS', 'CASHFLOW', 'Bills are higher than your balance',
        'The bills before the next income cost more than the current balance.',
        'CASHFLOW', 'shortBy > 0 && dailyLimit == 0', '{}', 'CRITICAL', NULL,
        'You will be {shortBy|money} short on {shortDate|date}',
        'Your safe daily limit is {dailyLimit|money}: the bills before {untilDate|date} need more than you have. Ask to pay one later, or plan extra income.',
        'You have {balance|money} now and bills of {bills|money} are coming up.',
        'OPEN', 'See forecast', '/safe-to-spend');
