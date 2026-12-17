# Sprint 2 - epic notes

Each Sprint 2 epic lives on its own branch and adds one file here. The file lists the backlog items, the
tables, the API and how to test the epic.

| Epic | Branch | Notes | Flyway |
|------|--------|-------|--------|
| E00-11 Demo seed data | `feature/E00-seed-data` | [e00-seed-data.md](e00-seed-data.md) | - |
| E09 Academic structure | `feature/E09-academic-structure` | [e09-academic-structure.md](e09-academic-structure.md) | V8 |
| E10 Assignments & exams | `feature/E10-assignments-exams` | [e10-assignments-exams.md](e10-assignments-exams.md) | V9 |
| E11 Study sessions | `feature/E11-study-sessions` | [e11-study-sessions.md](e11-study-sessions.md) | V10 |
| E12 Lecture materials | `feature/E12-lecture-materials` | [e12-lecture-materials.md](e12-lecture-materials.md) | V11 |
| E13 Flashcards | `feature/E13-flashcards` | [e13-flashcards.md](e13-flashcards.md) | V12 |
| E14 Academic progress | `feature/E14-academic-progress` | [e14-academic-progress.md](e14-academic-progress.md) | V13 |
| E15 Work tasks | `feature/E15-work-tasks` | [e15-work-tasks.md](e15-work-tasks.md) | V14 |
| E16 Work time | `feature/E16-work-time-management` | [e16-work-time-management.md](e16-work-time-management.md) | V15 |
| E17 Personal productivity | `feature/E17-personal-productivity` | [e17-personal-productivity.md](e17-personal-productivity.md) | V16 |
| E08 Smart expense entry | `feature/E08-smart-expense-entry` | [e08-smart-expense-entry.md](e08-smart-expense-entry.md) | V17 |

## Merge order

Merge in the order of the table. A branch that builds on an earlier epic carries identical copies of the
files it needs, so it builds and passes CI on its own. When the earlier branch is merged first, the copies
match and git merges them without conflicts.

## Shared extension points

- `com.dayora.common.spi.WorkloadSource` (E00): each epic that owns time reports its minutes. The E16 workload
  view adds up every source (classes E09, study E11, work E16, personal E17) without depending on those epics.
- `ModuleSummaryContributor` (E09): epics add rows to the module detail summary (assessments, study hours,
  materials, flashcards, grade).
- Frontend `slots` (E00, `registry.ts`): epics add tabs to the module detail page through the
  `study.module.tabs` slot.

## Demo data

`docker compose run --rm backend --demo-seed` deletes and rebuilds the demo account
(`demo@dayora.lk` / `Demo@2026`). Every epic adds a `SeedContributor`, so the demo always shows the features
that are merged.
