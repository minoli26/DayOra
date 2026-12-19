-- E21 Smart Insight Engine: rules live in the database, so a new rule is a new row
CREATE TABLE insight_rules (
    code             VARCHAR(40) PRIMARY KEY,
    type             VARCHAR(20)  NOT NULL,
    name             VARCHAR(100) NOT NULL,
    description      VARCHAR(300) NOT NULL,
    fact_source      VARCHAR(30)  NOT NULL,   -- which facts the condition is checked against
    condition        VARCHAR(500) NOT NULL,   -- e.g. percentUsed > #minPercent
    params           VARCHAR(500) NOT NULL DEFAULT '{}', -- thresholds, e.g. {"minPercent": 80}
    severity         VARCHAR(10)  NOT NULL,
    critical_when    VARCHAR(300),
    title_template   VARCHAR(200) NOT NULL,
    message_template VARCHAR(500) NOT NULL,
    reason_template  VARCHAR(500) NOT NULL,
    action_kind      VARCHAR(30),
    action_label     VARCHAR(60),
    action_link      VARCHAR(200),
    enabled          BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_insight_rules_severity CHECK (severity IN ('INFO', 'WARNING', 'CRITICAL'))
);

CREATE TABLE insight_rule_settings (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    rule_code  VARCHAR(40) NOT NULL REFERENCES insight_rules (code) ON DELETE CASCADE,
    enabled    BOOLEAN     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_insight_rule_settings UNIQUE (user_id, rule_code)
);

CREATE TABLE insights (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    rule_code        VARCHAR(40)  NOT NULL REFERENCES insight_rules (code) ON DELETE CASCADE,
    type             VARCHAR(20)  NOT NULL,
    severity         VARCHAR(10)  NOT NULL,
    title            VARCHAR(200) NOT NULL,
    message          VARCHAR(700) NOT NULL,
    friendly_message VARCHAR(700),
    reason           VARCHAR(700) NOT NULL,
    snapshot         TEXT         NOT NULL,
    action_kind      VARCHAR(30),
    action_label     VARCHAR(60),
    action_link      VARCHAR(200),
    dedupe_key       VARCHAR(200) NOT NULL,
    status           VARCHAR(10)  NOT NULL DEFAULT 'NEW',
    useful           BOOLEAN,
    resolved_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_insights_dedupe UNIQUE (user_id, dedupe_key),
    CONSTRAINT ck_insights_severity CHECK (severity IN ('INFO', 'WARNING', 'CRITICAL')),
    CONSTRAINT ck_insights_status CHECK (status IN ('NEW', 'SEEN', 'DISMISSED', 'ACTED'))
);
CREATE INDEX ix_insights_user_open ON insights (user_id, created_at DESC) WHERE resolved_at IS NULL;

-- Money set aside for a bill ("Reserve now"); counts until the bill is paid or skipped
CREATE TABLE bill_reservations (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID           NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    bill_id    UUID           NOT NULL UNIQUE REFERENCES bill_instances (id) ON DELETE CASCADE,
    amount     NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_bill_reservations_user ON bill_reservations (user_id);

INSERT INTO insight_rules (code, type, name, description, fact_source, condition, params, severity, critical_when,
                           title_template, message_template, reason_template, action_kind, action_label, action_link)
VALUES ('BUDGET_PACE', 'BUDGET', 'Budget running low',
        'A budget is nearly used up while there are still days left in the period.',
        'BUDGET', 'percentUsed >= #minPercent && remaining >= 0 && daysLeft > #minDaysLeft',
        '{"minPercent": 80, "minDaysLeft": 1}', 'WARNING', NULL,
        '{name} budget is {percentUsed|percent} used',
        'You have {remaining|money} left for {daysLeft|days}. Keep to {dailyLimit|money} a day and you stay within your budget.',
        'You spent {spent|money} of {available|money} and the budget runs until {periodEnd|date}.',
        'OPEN', 'See budget', '/budgets'),
       ('BUDGET_OVER', 'BUDGET', 'Budget exceeded',
        'A budget is used up before its period ends. Suggests a lower daily limit to recover.',
        'BUDGET', 'remaining < 0 && daysLeft > #minDaysLeft', '{"minDaysLeft": 1}', 'WARNING',
        'percentUsed >= 120',
        '{name} budget is {over|money} over',
        'There are {daysLeft|days} left. Keep to {recoveryLimit|money} a day, half of your usual {normalDaily|money}, to limit the damage.',
        'You spent {spent|money} of {available|money} and the budget runs until {periodEnd|date}.',
        'OPEN', 'See budget', '/budgets'),
       ('PAYMENT_RESERVE', 'PAYMENT', 'Reserve money for a bill',
        'A bill is due soon and the money that is not reserved yet would not cover it.',
        'BILL', '!reservedForThis && daysUntilDue <= #days && free < amount', '{"days": 7}', 'WARNING',
        'daysUntilDue <= 2',
        'Keep {amount|money} ready for {name}',
        '{name} is due on {dueDate|date} and you are {missing|money} short. Reserve what you have now so it isn''t spent on something else.',
        'Your balance is {balance|money}, {reserved|money} of it is reserved for other bills, and {name} costs {amount|money}.',
        'RESERVE_BILL', 'Reserve now', '/bills'),
       ('DEADLINE_LOAD', 'DEADLINE', 'Busy week ahead',
        'Several deadlines fall close together.',
        'DEADLINES', 'count >= #minCount', '{"days": 7, "minCount": 3}', 'WARNING', 'count >= 6',
        '{count} deadlines in the next {days|days}',
        'Start with "{firstTitle}", due {firstDue|date}. Block time for the others now while your calendar still has gaps.',
        'Due soon: {titles}.',
        'OPEN', 'Find free time', '/calendar?free=1');
