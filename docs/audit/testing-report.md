# Testing report

Results of 24 December 2026. The backend tests ran on the final code against real PostgreSQL and Redis containers, the
browser tests on the final Docker image with a new database.

## Automatic tests

| Suite | Before the audit | Now | Failed | Skipped |
|---|---|---|---|---|
| Backend unit tests | 258 | 269 | 0 | 0 |
| Backend integration tests | 124 | 176 | 0 | 0 |
| Frontend tests (Vitest) | 234 | 251 | 0 | 0 |
| Browser tests: phone, tablet, desktop, offline, main flows | not run | 151 | 0 | 0 |
| Browser tests: quality and accessibility (Chrome) | not run | 22 | 0 | 0 |
| Lint and TypeScript | no errors | no errors | - | - |
| Production build, frontend and Docker image | passed | passed | - | - |

**Coverage of the backend:** 89 % of all lines, 90 % in the service classes (required by E30-03: 70 %), 72 % of all
branches. The coverage of the frontend was not measured.

**About the last run:** in the last complete backend run, 157 of the 176 integration tests passed. The other 19 (three
classes) could not start, because the memory limit of the test container was too small for the compiled code. Repeated
with more space, all 19 passed. The coverage was measured in the complete run before the last two small fixes (F-56,
F-57), which had no failures.

No test was removed or weakened. Tests were changed only where the behaviour changed on purpose, for example the budget
score of the life balance.

## New tests

| Test | What it checks |
|---|---|
| `MoneyIntegrityIT` | Several requests at the same moment, deleted payments, changed bills |
| `ReportCacheIT` | Reports are never older than the data |
| `SessionSecurityIT` | Logout, password change, reset links, refresh tokens, limits, wrong input |
| `IsolationIT` | Every endpoint without a login, and with the data of another user |
| `JourneyIT` | The three personas of the proposal and a new user, through the whole API |
| `AssistantAiIT`, `AiFeaturesIT` | AI answers, errors, streaming, privacy, with a local stand-in for Claude |
| `StoredFilesIT` | File types, Office files, deletion, storage that is down |
| `OperationsIT`, `OutageTest` | Request ids, metrics, two servers, missing Redis or database, closed pages |
| `session.test.ts`, `queryClient.test.ts`, `ErrorBoundary.test.tsx` | Several tabs, refreshed pages, broken pages |

More cases were added to existing tests; the [audit report](audit-report.md) names the test for each defect.

## Connections between the modules

| Scenario of the brief | Checked by |
|---|---|
| 1, 2. A new, changed or deleted expense updates wallet, budget, reports, safe to spend, Today | `JourneyIT`, `ReportCacheIT`, `CashFlowIT`, `TodayIT` |
| 3. Paying a bill creates one expense and updates the calendar | `RecurringIT`, `MoneyIntegrityIT`, `CalendarIT` |
| 4, 6. Assignments and deadlines change planner and calendar | `PlannerIT`, `JourneyIT` |
| 5. A work shift appears in the calendar, conflicts and busyness | `JourneyIT`, `TimeMoneyIT` |
| 7. A study session changes log, progress and score | `StudyIT`, `ProgressIT`, `LifeBalanceIT` |
| 8. A flashcard review sets the next date | `FlashcardIT`, `Sm2Test` |
| 9. A bought shopping item creates one expense | `PersonalIT`, `MoneyIntegrityIT` |
| 10. Changed settings change the recommendations | `CashFlowIT`, `PlannerIT` |
| 11. Deleting removes what belongs to it | `PlannerIT`, `StoredFilesIT`, `AccountIT` |
| 12. No access after logout | `SessionSecurityIT`, `LiveUpdatesIT`, `session.test.ts` |

## Checks by hand on the temporary copy

| Check | Result |
|---|---|
| Install with an empty database | Ready after 50 seconds, 36 database versions applied |
| Update of a database with demo data (V33 to V35) | 65 ms; the content of all tables is identical |
| Go back to the old version on the new database | Works |
| Backup, delete 801 expenses and 30 events, restore | Every table identical |
| 600 interrupted and 40 parallel requests to Today | Correct answers, no error in the log |
| Redis switched off | App works, 0.02 to 0.5 s per request |
| File storage switched off | App works; uploads show a clear message |
| Database switched off | Clear message after 5 s, recovers by itself |
| Server program stopped by force | Starts again in about 18 s |
| 45 pages, phone and desktop, light and dark | No overlaps or cut texts |

## Not tested

| What | Why |
|---|---|
| Firefox and Safari | No browser downloads on this computer; they run in GitHub Actions after the push |
| Real phones: installing, push messages, microphone, touch | No devices |
| Answers of the real AI | No API key |
| AWS | Not installed |
| Real mail provider | Only the local test inbox |
| Screen readers with real users | Only automatic checks and the keyboard |
| Usability with 5 people, survey | Needs people |
