# E15 Work tasks

| Item | What was built |
|------|----------------|
| E15-01 Tasks | Title, description, priority (low to urgent), status, due date, estimate and tags. Filter by project, status, priority, tag, due (overdue, today, next 7 days) and text; sort by due date, priority, newest or title. |
| E15-02 Projects | Colour, description and deadline. Progress = done / total tasks, plus overdue count. Archive and restore. Deleting a project keeps its tasks. Names are unique per user (409 `PROJECT_NAME_TAKEN`). |
| E15-03 Kanban board | To do, In progress, Review, Done. Drag and drop with `@dnd-kit/core` (mouse, touch and keyboard). The server stores the column and position. |
| E15-04 Subtasks | One level of subtasks. Ticking one moves a "To do" parent to In progress. |
| E15-05 Eisenhower matrix | Do first, Schedule, Delegate, Eliminate. Importance is a flag; urgency is a flag or, when not set, "due within 2 days". Dragging between quadrants sets both flags. |

**Tables (V14):** `projects`, `work_tasks` (subtasks use `parent_id`), `work_task_tags`.

**API:** `/api/projects` (+ `/archive`, `/unarchive`), `/api/tasks` (filters as query parameters),
`/api/tasks/{id}/move`, `/api/tasks/{id}/quadrant`, `/api/tasks/{id}/subtasks`, `/api/tasks/{id}/done`.

**Package:** adds `@dnd-kit/core` to the frontend.

**Seed:** a weekend café job, a freelance website (with subtasks, an overdue invoice and a task in review) and
an archived hackathon project.

**Tests:** `TaskRulesTest`, `WorkTaskIT`, `work.test.tsx`.
