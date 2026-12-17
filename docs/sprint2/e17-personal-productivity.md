# E17 Personal - to-dos, routines, habits and shopping

| Item | What was built |
|------|----------------|
| E17-01 Personal to-dos | Title, notes, category, due date and time, a time estimate and an optional reminder. Views: Today, This week, All pending and Completed. Overdue items are flagged. A job sends one in-app reminder per to-do (09:00 when there is no time). |
| E17-02 Routines | Named routines with ordered steps, chosen weekdays and an expected duration. Each day gets its own checklist, created when first opened and by a job just after midnight. A routine is done when every step is ticked. |
| E17-03 Completion stats | Pending, overdue, done today and done this week, the completion rate, and a completed-vs-added chart for 7 to 90 days. |
| E17-04 Habits | Habits with a colour and a weekly target. Check-ins are one per day: future days are refused, and you can't go back more than 7 days. The page shows a 12-week grid with current and best streaks. |
| E17-05 Shopping list | Items with a quantity, a category and an estimated price. Buying an item can record an expense: groceries go to Food › Groceries (created if missing) and everything else to Shopping. Un-buying an item deletes that expense. You can clear all bought items at once. |

**Tables (V16):** `personal_tasks`, `routines`, `routine_steps`, `routine_instances`, `routine_step_checks`,
`habits`, `habit_checkins`, `shopping_items`.

**API:** `/api/personal-tasks` (+ `/stats`, `/{id}/done`), `/api/routines` (+ `/today`),
`/api/routine-instances/{id}/steps/{stepId}`, `/api/habits` (+ `/{id}/check`), `/api/shopping-items`
(+ `/{id}/buy`, `/{id}/unbuy`, `DELETE /bought`).

**Workload:** `PersonalWorkloadSource` adds to-do estimates and routine durations to the E16 combined workload as
PERSONAL minutes. It is a plain `WorkloadSource` bean, so this epic does not need E16 to build.

**Seed:** to-dos due today, this week and one overdue, nine completed ones, a morning and a wind-down routine, three
habits with streaks and a shopping list.

**Tests:** `PersonalMathTest`, `PersonalIT`, `personal.test.tsx`.
