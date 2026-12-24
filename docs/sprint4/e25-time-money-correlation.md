# E25 Time-money correlation engine

Branch `feature/E25-time-money-correlation` · builds on E18 (unified calendar), E02 (transactions), E05 (savings
goals), E21 (insight rules), E23 (expense history) · migration `V31__time_money.sql` (rule `HEAVY_WEEK`, nothing else is
stored: the analysis is computed on request from the calendar and the expenses). Page: **Time & money** (`/time-money`).

| Item | What was built |
|------|----------------|
| E25-01 Daily busyness score | `BusynessScore` (pure): `B = 100 × (0.40 S + 0.20 W + 0.25 D + 0.15 L)`; S = scheduled hours / 8 (classes, exams, meetings, study sessions, tasks and events with a time; not routines or bills), W = shift hours / 8, D = (deadlines due that day + 0.5 × due in the next two days) / 2, L = hours after 22:00 or before 06:00 / 2, each at most 1. `BusynessCalendar` builds the inputs from the calendar for past and future days (in 84-day chunks, items counted once). The page shows today's score with its parts and the next 14 days. |
| E25-02 Correlation analysis | `Correlation` (Commons Math `PearsonsCorrelation`): daily busyness against daily spending per category over the last 120 days (bills left out). A result is only used with at least 28 days, 8 days with spending in the category and p < 0.05; others show "Not enough evidence". Busy-day (≥ 50) and calm-day averages make the number understandable. |
| E25-03 Spending prediction model | `SpendingModel`: ordinary least squares (Commons Math `SimpleRegression`) of weekly spending on average weekly busyness, complete weeks only, at least 6. Evaluated on hold-out weeks: fitted on all but the last 4 weeks, MAE on those 4 compared with predicting the training average (baseline). Coming weeks get a predicted amount. |
| E25-04 Heavy-week warning | `HeavyWeek`: a coming week (next three) is heavy when its busyness is in the top quarter of past weeks (75th percentile) and ≥ 15% above the usual week. "In similar weeks you spent Rs. X more" = average spending of the top-quarter weeks − average of the others (at least two similar weeks, X ≥ Rs. 300). Tips come from the significant categories (meal prep for food and delivery, cheaper transport for rides) plus the reserve. **One-tap reserve** puts X rounded up to Rs. 100 into a savings goal "Busy week buffer · <date>" (safe-to-spend already leaves savings alone); tapping again only tops it up. Also an insight (rule `HEAVY_WEEK`, action "Reserve the money", hidden once reserved). |
| E25-05 Busyness vs spending chart | Recharts dual-axis chart by week: busyness bars (right axis, heavy coming weeks in red), actual spending line and the model's expected spending (dashed) on the left axis. |

**Demo data:** `TimeMoneySeedContributor` puts the busy weeks of the demo (already more expensive in the finance seed)
into the calendar as group-project evenings and late-night deadline crunches, with the delivered dinners, late rides
and printing they cost. On the seeded demo: delivered dinners r = 0.45 (p < 0.001), the model beats the baseline on
some days and not on others (see `docs/evaluation/ml-evaluation.md`; the page says which), and a heavy-week warning "Rs. 3,350 more" appears for the coming busy
week.

**API:** `GET /api/time-money` (today, next days, weeks, correlations, model with evaluation, heavy week);
`POST /api/time-money/reserve` `{weekStart}`. Setting: `dayora.time-money.min-extra` (default 300).

**Tests:** `BusynessScoreTest`, `CorrelationTest`, `SpendingModelTest` (fit, minimum weeks, hold-out MAE, heavy week),
`BusynessCalendarTest`, `TimeMoneyIT`, `time-money.test.tsx`. CI: `.github/workflows/e25-time-money-correlation.yml`.
