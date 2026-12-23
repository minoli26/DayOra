-- E25 Time-money correlation engine: the heavy-week warning (analysis is computed on request, nothing is stored)
INSERT INTO insight_rules (code, type, name, description, fact_source, condition, params, severity, critical_when,
                           title_template, message_template, reason_template, action_kind, action_label, action_link)
VALUES ('HEAVY_WEEK', 'SPENDING', 'Heavy week ahead',
        'A coming week is much busier than usual, and in similar weeks you spent more.',
        'HEAVY_WEEK', '!reserved && extra >= #minExtra', '{"minExtra": 300}', 'WARNING', NULL,
        'Busy week from {weekStart|date}: expect to spend {extra|money} more',
        'In similar weeks you spent {extra|money} more. {tip}',
        'Busyness {busyness}/100 against your usual {usualBusyness}. In your {similarWeeks} busiest weeks you spent {similarSpending|money} a week, in the others {otherSpending|money}.',
        'RESERVE_HEAVY_WEEK', 'Reserve the money', '/time-money');
