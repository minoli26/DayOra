# E20 "Today" dashboard

| Item | What was built |
|------|----------------|
| E20-01 Timeline | Everything on today's calendar in time order; all-day items on top. The running item is highlighted with the time left; otherwise the next one is marked. Tasks, to-dos, routines, assignments and study sessions can be ticked off (with undo); a work timer can be started for tasks and meetings. |
| E20-02 Money | Balance, spent today, spent this month, budget status, quick-add chips and an Add button. The overall budget is shown, or the one closest to its limit. |
| E20-03 Top 3 priorities | Ranked from deadline and priority, each with its reason. "Choose" lets the user pin up to three tasks. |
| E20-04 Next 7 days | Payments and deadlines in one list grouped by day, overdue first, with the total to keep ready. |
| E20-05 Smart cards | "For you" shows a card for every smart feature that is switched on, each with its reason. Without any, the widget is not there. |

**Ranking** (`PriorityMath`): `score = 100 x (0.6 x urgency + 0.4 x importance)`. Urgency is 1 when overdue and falls
in a straight line from 0.95 (due now) to 0.1 (14 days or more); 0.05 without a deadline. Importance comes from the
task's priority, the "important" flag, or an assignment's share of the module mark.

**Table (V23):** `today_pins`.

**API:** `GET /api/today`, `POST /api/today/complete`, `POST /api/today/pins`, `GET /api/today/priorities/candidates`.

**Design notes**

- One request feeds all four widgets. A module that fails is skipped instead of breaking the page.
- Areas the user switched off are left out of every list.
- Ticking off goes through the owning module: a study session is written to the study log with its planned length.
- The per-area widgets (upcoming payments, deadlines, today's classes, work this week) moved to their area pages
  (`areaOnly`), because the combined widgets show the same data.

**For other epics:** provide a `TodaySmartSource` bean and its card appears on the dashboard. E21 (insights) and E22
(safe-to-spend) do; the Life Balance Score (E26, Sprint 4) will use the same hook.

**Tests:** `PriorityMathTest`, `TodayIT`, `today.test.tsx`.
