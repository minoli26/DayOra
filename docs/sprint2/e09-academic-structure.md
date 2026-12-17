# E09 Academic structure

| Item | What was built |
|------|----------------|
| E09-01 Semesters | Create, edit, activate (only one active, enforced by a partial unique index), archive, delete. Week number and total weeks. |
| E09-02 Modules | Code, name, credits, lecturer, colour per semester. Codes are unique inside a semester (409 `MODULE_CODE_TAKEN`). |
| E09-03 Timetable | Weekly lecture, lab and tutorial slots with venue or link. Clashing slots are refused (409 `TIMETABLE_CLASH`). Week view at `/timetable`. |
| E09-04 Module page | `/study/modules/:id` with a summary that other epics extend and tabs added through the `study.module.tabs` slot. |

**Tables (V8):** `semesters`, `study_modules`, `lecture_slots`.

**API:** `/api/semesters` (+ `/active`, `/{id}/activate`, `/{id}/archive`), `/api/modules`,
`/api/modules/{id}`, `/api/modules/{id}/slots`, `/api/lecture-slots/{id}`, `/api/timetable?from&to`.

**Extension points:** `ModuleSummaryContributor` (rows on the module page) and `ClassWorkloadSource`
(class minutes for the workload view).

**Seed:** an archived Year 1 Semester 2 and an active Year 2 Semester 1 with five modules and nine weekly slots.

**Tests:** `TimetableTest`, `AcademicIT`, `study.test.tsx`.
