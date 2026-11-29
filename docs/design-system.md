# Design system and wireframes (E00-08)

The live design system is the code in `frontend/src/components/ui` and the tokens in
`frontend/src/index.css` + `tailwind.config.js`. The low-fidelity wireframes below fix the layout of each main
screen; high-fidelity Figma frames should follow the same structure.

## Principles

- **Mobile first.** Bottom navigation on phones, sidebar from 768 px. Works at 360, 768 and 1280 px.
- **Record in under 5 seconds.** Quick-add favourites are one tap; the add button is always visible.
- **Money is calm, alerts are clear.** Neutral surfaces; colour only for status (amber 80 %, red 100 %).
- **Explain numbers.** Every computed value (suggested budget, required savings) shows how it was calculated.

## Tokens

| Token | Light | Dark | Use |
|-------|-------|------|-----|
| `bg` | `#F6F7F9` | `#0B0F19` | Page background |
| `surface` | `#FFFFFF` | `#131926` | Cards, modals |
| `surface-2` | `#F1F5F9` | `#1C2434` | Hover, inputs, empty bars |
| `border` | `#E2E8F0` | `#2A3448` | Dividers |
| `fg` / `muted` | `#0F172A` / `#5C697C` | `#ECF0F6` / `#94A0B4` | Text |
| `brand` | `#0F766E` (teal) | `#2DD4BF` | Primary actions, progress |
| `success` / `warning` / `danger` | `#16A34A` / `#D97706` / `#DC2626` | lighter tints | Status |

Typography: Inter / system UI, tabular numbers for money. Radius: 12-18 px. Spacing: 4 px grid.

## Components

`Button` (primary, secondary, ghost, danger; sm/md/lg/icon; loading), `Card`, `CardHeader`, `StatCard`, `Modal`
(bottom sheet on mobile, focus handling, Esc to close), `ConfirmDialog`, `Input`, `Select`, `Textarea`, `Toggle`,
`Segmented`, `Tabs`, `Badge`, `ProgressBar` (auto colour at 80/100 %), `Spinner`, `EmptyState`, `ErrorBanner`,
`PageHeader`, `CategoryIcon`, `ChartCard` (responsive Recharts wrapper).

## Wireframes

### Today (dashboard)

```text
+--------------------------------------------------------------+
| DayOra                                  [moon] [bell 2] [NP] |
+-----------+--------------------------------------------------+
| Today     | Saturday, 28 November                            |
| Money     | Good morning, Nimal                              |
|  Transact.| +------------------------------+ +-------------+ |
|  Wallets  | | Money today            [+Add]| | Budgets     | |
|  Budgets  | | Balance   Spent today  Month | | Food  ███▒ 82%| |
|  Bills    | | Rs 7,700  Rs 530   Rs 19,800 | | Transport ▒ 40%| |
|  Goals    | | [Tea 80] [Bus 60] [Lunch 650]| +-------------+ |
|  Shared   | +------------------------------+ +-------------+ |
|  Reports  | +-------------+ +-------------+  | Goals       | |
| Account   | | Upcoming    | | (Sprint 2-3:|  | Laptop 64%  | |
|  Settings | | Boarding 3d | |  timeline,  |  +-------------+ |
|           | | Water    5d | |  safe-to-   |                  |
|           | +-------------+ |  spend...)  |                  |
+-----------+--------------------------------------------------+
| mobile: [Today] [Transactions] [Budgets] [Bills] [More]      |
```

### Finance - transactions

```text
Transactions                         [Filters] [Add income] [Add expense]
[Tea 80] [Bus 60] [Lunch out 650]   You often add: [+ Printing 120]
Filters: search | from | to | category | type | wallet | min | max
Today                                    Spent Rs 530
 (cup) Tea                 09:10 Food/Tea time        -Rs 80   [...]
 (bus) Bus to campus       08:05 Transport/Bus        -Rs 60   [...]
Yesterday                     +Rs 20,000  Spent Rs 1,250
 ...                                          [Newer] Page 1 of 4 [Older]
```

### Finance - budgets / bills / reports

```text
Budgets: cards [icon Food  82%] progress bar, "Rs 4,100 of Rs 5,000 - Rs 900 left, ~Rs 300/day"
         Suggested realistic budgets: "Food: Rs 9,000 / month - average Rs 8,500, rising Rs 500/month [Use this]"
Bills:   tabs Upcoming | Calendar | All recurring ; overdue list in red ; [Pay] opens amount + date
Reports: period select ; donut by category ; daily bars + budget line ; month vs last month table ;
         7x24 heatmap ; income vs expenses + savings rate ; [CSV] [PDF report]
```

### StudyFlow (Sprint 2)

```text
Modules grid (colour per module) -> Module page tabs: Overview | Assignments | Exams | Materials | Quizzes
Assignments list with countdown chips; focus timer card (25:00, start/pause, sessions today)
```

### Work (Sprint 2)

```text
Tabs: List | Kanban (To do | In progress | Review | Done) | Matrix (urgent/important 2x2)
Shifts & meetings list; time log per task (estimated vs actual)
```

### Calendar (Sprint 3)

```text
FullCalendar day/week/month; filter chips Study | Work | Personal | Finance; clash warning banner with 3 suggested slots
```

### Insights (Sprint 3-4)

```text
Insight cards: severity colour, reason ("You spent Rs 6,200 on food, budget Rs 5,000"), action button,
[useful] [not useful] [dismiss]; Life Balance gauge + radar
```
