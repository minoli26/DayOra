# E24 Auto study scheduler

Branch `feature/E24-auto-study-scheduler` · builds on E10 (assignments, exams), E11 (study sessions), E18 (calendar
free time) and E21 (insight rules) · migration `V30__study_planner.sql` (tables `planner_settings`,
`study_plan_blocks`, rule `DEADLINE_RISK`). Page: **Study → Study planner** (`/planner`).

| Item | What was built |
|------|----------------|
| E24-01 Priority score | `StudyPriority` (pure, unit-tested): `P = 100 × (0.40 U + 0.25 W + 0.20 E + 0.15 D)` with U = urgency `1 − daysLeft/21`, W = grade weight / 50, E = remaining hours / 20, D = (difficulty − 1)/4, each clamped to 0..1. Remaining hours = effort × (1 − progress) for assignments (2 + 2 × difficulty h when no estimate) and revision hours by exam type × (1 − readiness) for exams (final 12 h, midterm 8, practical 4, viva 3, quiz 2). The score is computed fresh on every plan, so it follows any change of its inputs. The page shows each part. |
| E24-02 Scheduling algorithm | `GreedyScheduler` (pure), one block at a time: the next block goes to the item with the highest `P × (1 − r) + 100 × r`, where r = deadline pressure = work left / study time still possible before its deadline (free time capped by the daily maximum). The most important item leads, but an item running out of time is never starved by a more important one due later. Each block is tried at every quarter hour of the free intervals; lowest penalty wins. Hard constraints: free time only (the calendar already removes lectures, shifts, meetings, routines, events and the sleep window), ends before the deadline (exams: one hour before the start), no block across midnight, daily maximum including other study sessions, weekends only if allowed, a break before and after every block. Work that does not fit is reported. A 30-item week plans in milliseconds (test limit 2 s). |
| E24-03 Preferences | Preferred windows (morning, afternoon, evening, night; first default from the profile's preferred study time), maximum per day, block length, break, days ahead, weekends, automatic re-planning. Soft constraints are penalties: outside preferred time +3, after 22:30 +4, the same item twice a day +1.5, day already busy up to +2, later towards the deadline up to +2, on the due date +1.5. Each block says why it was placed there. Items due after the planning horizon only get their fair share of it (`remaining × horizon / days left`). |
| E24-04 Review and accept | *Make my plan* creates **proposed** blocks, shown dashed on a week calendar over the grey busy time. Drag a block to move it; click it for the reason, *Accept*, *Lock* or *Remove*. *Accept all* turns blocks into ordinary study sessions (calendar, Today, study log work unchanged). Accept checks the time is still free. A block moved by hand is locked. |
| E24-05 Automatic re-planning | A change to an assignment, exam, task or the calendar re-plans in the background after commit (merged per user); every night at 05:15 the missed-session check runs. Accepted blocks in the past without a done or logged session become **missed**; future accepted blocks that no longer fit (item done, deadline earlier, something else now in that time, session deleted) are removed. Their time is put back into the calendar at once; new work is only proposed. Locked blocks never move. A per-user advisory lock stops two re-plans from running at once. |
| E24-06 Deadline risk | `DeadlineRisk`: usable time = min(free waking minutes before the deadline × 0.5, daily maximum × days left); risk = unplanned minutes / usable time (≥ 0.8 high). Shown per item, as a red alert on the page, as a Today card ("Deadline at risk"), and as the insight rule `DEADLINE_RISK` (fact source `STUDY_RISK`, critical when risk ≥ 1.2) with the number of extra blocks to add. |

**API:** `GET /api/planner` (blocks, items with priority breakdown and risk, busy time); `POST /api/planner/generate`;
`POST /api/planner/accept` `{ids}` (all proposed when empty); `POST /api/planner/replan`;
`PUT /api/planner/blocks/{id}` `{start}`; `PUT /api/planner/blocks/{id}/lock?locked=`; `DELETE /api/planner/blocks/{id}`;
`GET|PUT /api/planner/settings`.

**Configuration:** `dayora.planner.auto-replan` (default true), `dayora.jobs.study-replan` (cron, default 05:15).

**Tests:** `StudyPriorityTest` (formula, clamping, inputs change the score), `GreedySchedulerTest` (free time and
deadline, breaks, daily maximum, priority order, tight deadline not starved, preferred window, weekends, past time, < 2 s), `DeadlineRiskTest`,
`PlannerIT` (propose, accept into sessions, lock, move, automatic re-plan on submission and on a new calendar event,
new work stays proposed, risk, validation, other users), `planner.test.tsx`. CI:
`.github/workflows/e24-auto-study-scheduler.yml`.
