# E14 Academic progress

| Item | What was built |
|------|----------------|
| Grade scale | Editable letter-to-points scale (default A+ 4.0 ... E 0.0). Gaps and duplicates are refused. |
| Module progress | Weighted average of assignment and exam scores per module with an up / down / flat trend (latest score vs the earlier average, 3-point threshold). |
| Module results | Enter a letter or a mark; the mark is converted with the scale. |
| GPA | Semester and cumulative GPA, credit weighted. |
| What-if | Predict the semester GPA from expected grades and work out the average grade needed for a target cumulative GPA. |

**Tables (V13):** `grade_scale`, `module_results`.

**API:** `/api/progress/modules`, `/api/grade-scale` (+ `/reset`), `/api/modules/{id}/result`, `/api/gpa`,
`/api/gpa/predict`.

**Tests:** `GpaMathTest`, `ProgressIT`, `progress.test.tsx`.
