# E11 Study sessions

| Item | What was built |
|------|----------------|
| E11-01 Plan sessions | Planned sessions per module (optionally for an assignment). Sessions that clash with a fixed lecture are refused (409 `CLASHES_WITH_CLASS`). |
| E11-02 Pomodoro timer | 25/5 timer with a 15-minute break after every 4th block. It survives page reloads (time-stamp based, saved in local storage) and rings with a sound and a notification. |
| E11-03 Log time | Timer and manual logs with focus rating. Logging against a planned session marks it done. Future logs are refused. |
| E11-04 Statistics | Planned vs actual per week and per module, streak, average focus, completion. |

**Tables (V10):** `study_sessions`, `study_logs`.

**API:** `/api/study-sessions`, `/api/study-logs`, `/api/study-stats?weeks=`.

**Extension points used:** `StudyWorkloadSource` (study minutes), `StudyModuleSummary` (hours on the module page).

**Tests:** `StudyMathTest`, `StudyIT`, `study-sessions.test.tsx`.
