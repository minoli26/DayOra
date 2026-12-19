# E18 Unified calendar

| Item | What was built |
|------|----------------|
| E18-01 Event model | One `CalendarItem` shape for every module: id, source type and id, start/end, all-day, category, colour, fixed, repeating, movable, blocking (takes up time). Each module adds a `CalendarSource` bean that reads through that module's public service. The user can also add their own events, one-off or repeating (RRULE subset: `FREQ=DAILY/WEEKLY/MONTHLY`, `INTERVAL`, `BYDAY`, `COUNT`, `UNTIL`). |
| E18-02 Day / week / month views | FullCalendar time grid (day, week) and month grid. Colours by area: study indigo, work amber, personal rose, money teal. Deadlines are outlined markers and fixed items show a lock. |
| E18-03 Filters | Show or hide an area, a single item type or a study module. Saved per user (`calendar_preferences`) together with the last view. |
| E18-04 Drag and drop | Drag or resize to reschedule meetings, study sessions, task due times, to-dos, shifts, lectures and the user's own events. For repeating items the user chooses "this event" or "all events". Lectures and shifts are weekly patterns, so they always move as a series. Fixed commitments need confirmation (HTTP 409 `FIXED_ITEM` without it). |
| E18-05 Free-slot finder | Free time between wake-up and bedtime (from the profile's sleep window, default 06:00-23:00), with a 10-minute buffer around busy blocks and a minimum length. Free time in the past is never offered. A search covers at most 62 days. `CalendarService.freeIntervals` is the in-process API for the study scheduler and for insights. |
| E18-06 Conflict detection | A sweep over blocking items finds every overlapping pair. Before a move the client checks the new time and gets up to three free alternatives of the same length within +/-3 days, nearest first, on a 15-minute grid. A nightly job (06:00) scans the next 14 days and sends one `CALENDAR_CONFLICT` notification per new clash. It also publishes `CalendarConflictDetectedEvent`, which E21 turns into an insight. |
| E18-07 Tests | `RecurrenceRuleTest`, `FreeSlotFinderTest`, `ConflictDetectorTest`, `CalendarServiceTest`, `CalendarIT` and `calendar.test.tsx`. |

**Tables (V21):** `calendar_events`, `calendar_event_exceptions` (one moved or cancelled occurrence),
`calendar_preferences`, `calendar_conflict_alerts` (which clashes were already reported).

**API (`/api/calendar`):**

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/events?from&to&filtered` | Items in a range of at most 92 days |
| POST | `/move` | `{eventId, originalStart, start, end, scope, confirmFixed}` |
| POST | `/conflicts/check` | `{start, end, ignoreId}` returns clashes and alternatives |
| GET | `/conflicts?from&to` | Every clash in the range |
| GET | `/alternatives?start&end&ignoreId` | Three nearest free slots of the same length |
| GET | `/free-slots?from&to&minMinutes&buffer` | Free time |
| GET/PUT | `/preferences` | Filters and default view |
| GET/POST/PUT/DELETE | `/custom[/{id}]` | The user's own events. To remove a single occurrence, DELETE with `scope=THIS&occurrence=yyyy-MM-dd` |

**Item ids:** `TYPE:sourceId`, plus `@yyyy-MM-dd` for one occurrence of a repeating item
(`SHIFT:4f..@2026-12-21`).

**Design notes**

- A source that throws is logged and skipped, so one broken module can't blank the whole calendar.
- Assignments, exams, bills and income can't be dragged: their dates belong to the lecturer or the biller.
  Task deadlines can be dragged, and dragging one changes its due time.
- Moving a repeating event's whole series shifts its start by the same amount as the dragged occurrence. A
  `BYDAY` rule shifts its days with it. Earlier "this event" changes are reset, because their dates no longer
  line up.
- `UserDirectory.allUserIds()` was added to the auth module's public API for per-user nightly jobs.

**Seed:** repeating gym (Mon/Wed/Fri 18:00), Sunday family lunch, and a dentist visit that clashes with the
Saturday café shift.
