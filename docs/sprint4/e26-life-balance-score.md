# E26 Life Balance Score

Branch `feature/E26-life-balance-score` · builds on budgets and savings goals, work and personal tasks, assignments,
study sessions and logs, quizzes (E12), habits and the unified calendar (E18) · migration `V32__life_balance.sql`
(tables `life_balance_settings`, `life_balance_scores`). Page: **Life balance** (`/life-balance`), plus a Today card.

| Item | What was built |
|------|----------------|
| E26-01 Dimension scores | `BalanceScore` (pure), each 0–100 from parts: **Financial** = 0.6 budget adherence (spent within the limit, prorated to the counted days; over the limit loses the overspent share) + 0.4 savings pace (saved ÷ what the goal's plan expected by then). **Productivity** = things due (work tasks, assignments, personal tasks) done on or before their due time ÷ things due. **Learning** = 0.6 studied ÷ planned study minutes + 0.4 quiz average. **Well-being** = 0.4 sleep window kept (nights without calendar items or study inside the profile's sleep window) + 0.3 rest (days with ≥ 2 free waking hours) + 0.3 habit check-ins ÷ target. A part without data is left out and the others are renormalised; a dimension without any data is "no data", never 0. `BalanceInputs` collects the week from the database and the calendar. |
| E26-02 Weighted score, custom weights | Overall = Σ weight × dimension ÷ Σ weights of dimensions with data. Default 25/25/25/25; four sliders and presets (Exam season, Saving up, Look after me); must add up to 100 (checked in the UI, the API and a database CHECK). A dimension weighted 0 is ignored. |
| E26-03 Weekly calculation and history | Weeks run Monday to Sunday. Every Monday 02:30 (`dayora.jobs.life-balance`) last week is stored for every user (`life_balance_scores`, upsert). Missing weeks (first visit, missed job) are filled in on the next visit, at most 12 weeks back and never before the user's first data. This week is calculated live up to yesterday. History stores the dimension scores, so changing weights re-weights the whole history. |
| E26-04 Visualisation | Gradient hero with the score ring, level (Thriving / Well balanced / A bit uneven / Out of balance), change since last week and a radar of the four dimensions; a card per dimension with its parts; week-by-week line chart (overall bold, dimensions thin). Today card "Life Balance 72/100 (+6)". |
| E26-05 Weakest-area suggestion | The lowest dimension that counts gets one concrete step with the reason from the data, e.g. "Bring Food back within budget: you spent Rs. 9,000 against Rs. 5,000", "Protect your sleep window: busy after bedtime on 3 nights (Mon, Wed, Thu)", with a link to the page that fixes it. |

**API:** `GET /api/life-balance` (current week, last week, change, history, weights, weakest);
`PUT /api/life-balance/weights` `{financial, productivity, learning, wellbeing}` (sum 100).

**Tests:** `BalanceScoreTest` (parts and weights, missing data, custom weights, suggestions, zero weight),
`BalanceInputsTest` (overlap), `LifeBalanceIT` (no history before the user existed, weights validation),
`life-balance.test.tsx`. CI: `.github/workflows/e26-life-balance-score.yml`.
