# ER model (E00-05)

Covers every main entity in proposal section 9.2. Tables marked **(Sprint 1)** exist now as Flyway migrations
V2-V7; the rest are the agreed design for later sprints and get their own migrations then.

## Design rules

- Every user-owned table has `user_id` (FK to `users`, `ON DELETE CASCADE`) and every query filters by it.
- Primary keys are UUIDs; timestamps are `TIMESTAMPTZ` stored in UTC; dates the user sees use Asia/Colombo.
- Money is `NUMERIC(14,2)` (LKR cents).
- Indexes on `(user_id, <date column>)` for every list / report query, e.g. `ix_tx_user_occurred`,
  `ix_bill_instances_user_due`, `ix_notifications_user`.
- **Shared calendar design:** lectures, shifts, meetings, deadlines, study sessions, routines and bills all map
  to one `calendar_events` row with `source_type` + `source_id` (E18-01). Feature tables keep their own data;
  the calendar row is the timeline view of it. Tasks from study, work and personal life share one `tasks` table
  with a `context` column (STUDY / WORK / PERSONAL).

## Sprint 1 schema

```mermaid
erDiagram
    users ||--|| user_profiles : has
    users ||--o{ refresh_tokens : has
    users ||--o{ password_reset_tokens : has
    users ||--o{ wallets : owns
    users ||--o{ categories : owns
    categories ||--o{ categories : "parent of"
    users ||--o{ transactions : records
    wallets ||--o{ transactions : "from"
    categories ||--o{ transactions : classifies
    users ||--o{ favourites : has
    users ||--o{ budgets : sets
    categories ||--o{ budgets : limits
    budgets ||--o{ budget_alerts : "alerted at"
    users ||--o{ notifications : receives
    users ||--o{ recurring_items : has
    recurring_items ||--o{ bill_instances : generates
    bill_instances ||--o{ bill_reminders : "reminded by"
    bill_instances |o--o| transactions : "paid by"
    users ||--o{ savings_goals : has
    savings_goals ||--o{ goal_contributions : has
    expense_groups ||--o{ group_members : has
    users ||--o{ group_members : "is"
    expense_groups ||--o{ shared_expenses : has
    shared_expenses ||--o{ shared_expense_shares : "split into"
    shared_expense_shares |o--o| transactions : "recorded as"
    expense_groups ||--o{ settlements : has

    users {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar name
        varchar role
    }
    user_profiles {
        uuid id PK
        uuid user_id FK
        varchar user_type
        varchar income_type
        int payday_day
        varchar currency
        time sleep_start
        time sleep_end
        varchar preferred_study_time
        varchar theme
        bool onboarding_completed
    }
    wallets {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar type
        numeric opening_balance
        bool archived
    }
    categories {
        uuid id PK
        uuid user_id FK
        uuid parent_id FK
        varchar name
        varchar icon
        varchar color
        bool hidden
        bool system
    }
    transactions {
        uuid id PK
        uuid user_id FK
        varchar type
        numeric amount
        uuid wallet_id FK
        uuid to_wallet_id FK
        uuid category_id FK
        varchar payment_method
        varchar income_type
        timestamptz occurred_at
        varchar note
        varchar merchant
        varchar receipt_key
    }
    favourites {
        uuid id PK
        uuid user_id FK
        varchar label
        numeric amount
        uuid category_id FK
        int use_count
    }
    budgets {
        uuid id PK
        uuid user_id FK
        uuid category_id FK
        varchar period
        numeric amount
        bool rollover
        bool active
    }
    budget_alerts {
        uuid id PK
        uuid budget_id FK
        date period_start
        smallint threshold
    }
    notifications {
        uuid id PK
        uuid user_id FK
        varchar type
        varchar severity
        varchar title
        varchar link
        timestamptz read_at
    }
    recurring_items {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar direction
        numeric amount
        varchar amount_type
        varchar frequency
        smallint due_day
        date start_date
        date end_date
        varchar reminder_offsets
    }
    bill_instances {
        uuid id PK
        uuid recurring_id FK
        date due_date
        numeric amount
        varchar status
        uuid transaction_id FK
    }
    bill_reminders {
        uuid id PK
        uuid instance_id FK
        smallint offset_days
    }
    savings_goals {
        uuid id PK
        uuid user_id FK
        varchar name
        numeric target_amount
        date deadline
        varchar image_key
    }
    goal_contributions {
        uuid id PK
        uuid goal_id FK
        numeric amount
        date occurred_on
    }
    expense_groups {
        uuid id PK
        varchar name
        uuid created_by FK
    }
    group_members {
        uuid id PK
        uuid group_id FK
        uuid user_id FK
        varchar invited_email
        varchar status
    }
    shared_expenses {
        uuid id PK
        uuid group_id FK
        uuid paid_by FK
        numeric amount
        varchar split_type
    }
    shared_expense_shares {
        uuid id PK
        uuid shared_expense_id FK
        uuid user_id FK
        numeric share_amount
        uuid transaction_id FK
    }
    settlements {
        uuid id PK
        uuid group_id FK
        uuid from_user FK
        uuid to_user FK
        numeric amount
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
    }
    password_reset_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz used_at
    }
```

## Planned entities (Sprints 2-4)

```mermaid
erDiagram
    users ||--o{ semesters : has
    semesters ||--o{ modules : contains
    modules ||--o{ lecture_slots : "timetable"
    modules ||--o{ assignments : has
    modules ||--o{ exams : has
    modules ||--o{ study_sessions : has
    modules ||--o{ lecture_materials : has
    lecture_materials ||--o{ document_chunks : "split into (pgvector)"
    modules ||--o{ quizzes : has
    users ||--o{ flashcards : has
    users ||--o{ projects : has
    projects ||--o{ tasks : contains
    users ||--o{ tasks : has
    users ||--o{ meetings : has
    users ||--o{ routines : has
    users ||--o{ habits : has
    users ||--o{ calendar_events : "timeline"
    users ||--o{ reminders : has
    users ||--o{ insights : receives
    rules ||--o{ insights : produces
    users ||--o{ balance_scores : "weekly"

    tasks {
        uuid id PK
        varchar context
        varchar priority
        varchar status
        timestamptz deadline
    }
    calendar_events {
        uuid id PK
        varchar source_type
        uuid source_id
        timestamptz starts_at
        timestamptz ends_at
        varchar rrule
        bool fixed
    }
    document_chunks {
        uuid id PK
        uuid material_id FK
        int page
        text content
        vector embedding
    }
    insights {
        uuid id PK
        varchar type
        varchar severity
        text reason
        jsonb data_snapshot
        varchar status
    }
```
