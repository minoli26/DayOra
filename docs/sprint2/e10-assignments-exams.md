# E10 Assignments and exams

| Item | What was built |
|------|----------------|
| E10-01 Assignments | Title, module, due date, weight, effort and difficulty. |
| E10-02 Status flow | Not started, In progress, Submitted, Graded. Every change is logged. Grading needs marks (400 `MARKS_REQUIRED`, `MARKS_TOO_HIGH`). |
| E10-03 Exams | Mid-term, final, quiz, practical or viva with venue, duration and topics. Readiness = topics ready / total. Results can be recorded. |
| E10-04 Countdowns | Live countdown with urgency: overdue, under 48 hours, under 7 days, later. Dashboard widget of upcoming deadlines. |
| E10-05 Checklists | Subtasks per assignment. Ticking the first one moves the assignment to In progress. |

**Tables (V9):** `assignments`, `assignment_status_log`, `assignment_subtasks`, `exams`, `exam_topics`.

**API:** `/api/assignments` (+ `/status`, `/grade`, `/history`, `/subtasks`), `/api/exams` (+ `/topics`,
`/result`), `/api/deadlines?days=`.

**Seed:** per module a graded coursework, an open group project with a checklist, a mid-term with a result and
a final in the next busy week.

**Tests:** `CountdownTest`, `AssessmentIT`, `assessments.test.tsx`.
