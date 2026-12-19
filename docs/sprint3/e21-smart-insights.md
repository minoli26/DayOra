# E21 Smart insight engine

| Item | What was built |
|------|----------------|
| E21-01 Model | Severity info / warning / critical, message, reason, JSON snapshot of the facts, and a status: new, seen, dismissed or acted. |
| E21-02 Rules | Rules are rows in `insight_rules`: fact source, condition, thresholds, templates, severity. Each can be switched off globally (`enabled`) or per user. |
| E21-03 Events | Transactions, budgets, bills, goals, tasks and calendar changes start an evaluation in the background after commit. A unique key per rule, thing and period prevents duplicates. |
| E21-04 Budget rules | `BUDGET_PACE` (80% used with days left) and `BUDGET_OVER`; both recommend a daily limit. |
| E21-05 Payment reserve | Due within 7 days and `balance - reserved < amount`. "Reserve now" sets the money aside until the bill is paid. |
| E21-06 Deadline load | Three or more deadlines within 7 days; links to the free time of the calendar. The auto scheduler (E24) is planned for Sprint 4. |
| E21-07 Feed | Filter by type and severity, dismiss, useful / not useful, history. |
| E21-08 Ranking | `severity (1-3) x usefulness (0-2)`, where usefulness = `2 x (useful + 1) / (all votes + 2)`. |
| E21-09 Friendly text | Claude rewrites the message. A reply with any number that is not in the original is rejected. Without an API key the template text is shown. |
| E21-10 Priority helper | Tasks, deadlines and bills in one list: `100 x (0.5 urgency + 0.35 importance + 0.15 cost share)`, each with its reason. |

**Tables (V24):** `insight_rules`, `insight_rule_settings`, `insights`, `bill_reservations`.

**API:** `GET /api/insights?type=&severity=&history=`, `POST /api/insights/seen`,
`POST /api/insights/{id}/dismiss|feedback|act`, `GET /api/insights/priorities`, `GET /api/insight-rules`,
`PUT /api/insight-rules/{code}`, `/api/bill-reservations`.

**Job:** time-based rules are checked again every day at 06:00.

## Adding a rule

Insert a row; no code is needed as long as the facts exist:

```sql
INSERT INTO insight_rules (code, type, name, description, fact_source, condition, params, severity,
                           title_template, message_template, reason_template)
VALUES ('ONE_DEADLINE', 'DEADLINE', 'A deadline is close', 'One deadline soon.', 'DEADLINES',
        'count == 1', '{"days": 2}', 'INFO', '{firstTitle} is due soon', 'It is due {firstDue|date}.', 'Due: {titles}.');
```

Facts per source: `BUDGET` (name, percentUsed, daysLeft, remaining, over, dailyLimit, ...), `BILL` (name, amount,
daysUntilDue, balance, reserved, free, missing, ...), `DEADLINES` (count, firstTitle, firstDue, titles).
Formats: `money`, `percent`, `date`, `days`. Conditions are Spring Expressions in a restricted context: they can compare
facts but can't call Java code.

**Design notes**

- An insight is updated while its situation lasts and resolved when it is over. Dismissed and handled insights stay
  closed. An insight that becomes more severe is announced again.
- All figures come from tested Java code. The LLM only rephrases.
- `EntityChangePublisher` is a JPA listener on the entities rules depend on, so modules don't know the engine.

**Tests:** `InsightRulesTest` (one test per rule, read from the migration), `InsightMathTest`, `InsightIT`,
`insights.test.tsx`.
