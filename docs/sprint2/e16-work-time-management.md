# E16 Work - meetings, shifts and time logging

| Item | What was built |
|------|----------------|
| E16-01 Meetings | Title, time, location, video link, notes, optional project and a reminder (10 minutes to 1 day before). A job runs every minute and sends one in-app notification per meeting. Changing the time re-arms the reminder. |
| E16-02 Work shifts | Weekly repeating shifts (days, start and end time, date range, location, fixed flag). The week view shows meetings and shifts together. |
| E16-03 Time logging | Start/stop timer for a task or a description. Only one timer can run (checked in code and by a partial unique index). Manual entries are checked for overlaps, future times and a 16-hour maximum. |
| E16-04 Estimated vs actual | Per task and per project for any period, with the difference in percent. |
| E16-05 Combined workload | Classes, study, work and personal minutes per day and per week against a weekly limit (default 60 hours). Overloaded weeks show a warning. Time logged inside a shift is not counted twice. |

**Tables (V15):** `meetings`, `work_shifts`, `time_entries`, `workload_settings`.

**API:** `/api/meetings`, `/api/shifts`, `/api/work-schedule`, `/api/time-entries` (+ `/running`, `/start`,
`/stop`), `/api/time-report`, `/api/workload`, `/api/workload/settings`.

**How the workload view stays decoupled:** `WorkloadService` takes every `WorkloadSource` bean. Areas whose epic
is not merged yet count as zero.

**Seed:** weekend café shifts, weekly client check-ins, a launch review, three weeks of logged time and a
45-hour limit, so busy weeks show the overload warning.

**Tests:** `ShiftMathTest`, `WorkTimeIT`, `work-time.test.tsx`.
