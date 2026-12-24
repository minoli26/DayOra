# Data model (E00-05)

The database as it is after migration V36: **89 tables**, made only by the Flyway migrations in
`backend/src/main/resources/db/migration` (V26, V28, V31, V34 and V36 mostly change existing tables or add indexes).
The diagrams below were generated from the running database on 24 December 2026.

## Design rules

- Every table with user data has `user_id` (foreign key to `users`, `ON DELETE CASCADE`), and every query filters by it.
  Shared expenses are the exception: they belong to a group, and access depends on membership.
- Primary keys are UUIDs. Points in time are `TIMESTAMPTZ` in UTC; days the user sees are `DATE` in Asia/Colombo.
- Money is `NUMERIC(14,2)` and `BigDecimal`, never floating point.
- Lists and reports have an index on `(user_id, <date>)`, for example `ix_tx_user_occurred`. Columns that point to
  transactions are indexed too (V36), because deleting a transaction has to look there.
- **One calendar without copies (E18):** lectures, exams, assignments, shifts, meetings, study sessions, routines, tasks
  and bills stay in their own tables. A `CalendarSource` per module turns them into one common event when the calendar is
  read. `calendar_events` only holds events that the user adds in the calendar itself. A changed or deleted source can
  therefore never leave an old event behind.
- Text of lecture notes is stored in `document_chunks` with a `vector` column (pgvector) for the search by meaning.
- **Files** are in S3-compatible storage; tables only keep their key. When a row with a file is deleted, a trigger adds
  the key to `stored_file_deletions` (V35), and a job deletes the file and retries when the storage is away.
- `users` is linked to almost every table. To keep the diagrams readable, only the first one shows it.


## Accounts and sessions (E01, E29)

```mermaid
erDiagram
    users ||--o{ password_reset_tokens : user_id
    users ||--o{ refresh_tokens : user_id
    users ||--o{ user_profiles : user_id
    password_reset_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash
        timestamptz expires_at
        timestamptz used_at
    }
    pending_file_deletions {
        uuid id PK
        uuid owner_id
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash
        timestamptz expires_at
        timestamptz revoked_at
        uuid session_id
    }
    stored_file_deletions {
        varchar file_key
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
        bool notify_budget_alerts
        bool notify_bill_reminders
        bool notify_email
        bool onboarding_completed
        varchar areas
    }
    users {
        uuid id PK
        varchar email
        varchar password_hash
        varchar name
        varchar role
        bool enabled
    }
```

## Money: transactions, budgets, bills, savings (E02-E05, E08, E22, E28)

```mermaid
erDiagram
    recurring_items ||--o{ bill_instances : recurring_id
    transactions |o--o{ bill_instances : transaction_id
    bill_instances ||--o{ bill_reminders : instance_id
    bill_instances ||--o{ bill_reservations : bill_id
    budgets ||--o{ budget_alerts : budget_id
    categories |o--o{ budgets : category_id
    savings_goals ||--o{ cash_flow_excluded_goals : goal_id
    categories |o--o{ categories : parent_id
    categories ||--o{ favourites : category_id
    wallets |o--o{ favourites : wallet_id
    savings_goals ||--o{ goal_contributions : goal_id
    categories |o--o{ recurring_items : category_id
    wallets |o--o{ recurring_items : wallet_id
    categories ||--o{ smart_entry_corrections : category_id
    categories |o--o{ smart_entry_corrections : predicted_category_id
    categories |o--o{ transactions : category_id
    wallets |o--o{ transactions : to_wallet_id
    wallets ||--o{ transactions : wallet_id
    bill_instances {
        uuid id PK
        uuid user_id FK
        uuid recurring_id FK
        date due_date
        numeric amount
        varchar status
        uuid transaction_id FK
        timestamptz settled_at
    }
    bill_reminders {
        uuid id PK
        uuid instance_id FK
        smallint offset_days
    }
    bill_reservations {
        uuid id PK
        uuid user_id FK
        uuid bill_id FK
        numeric amount
    }
    budget_alerts {
        uuid id PK
        uuid user_id FK
        uuid budget_id FK
        date period_start
        smallint threshold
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
    cash_flow_excluded_goals {
        uuid id PK
        uuid user_id FK
        uuid goal_id FK
    }
    cash_flow_settings {
        uuid id PK
        uuid user_id FK
        numeric buffer
        numeric smoothing_factor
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
        int sort_order
    }
    favourites {
        uuid id PK
        uuid user_id FK
        varchar label
        numeric amount
        uuid category_id FK
        uuid wallet_id FK
        varchar payment_method
        varchar note
        int use_count
        timestamptz last_used_at
    }
    goal_contributions {
        uuid id PK
        uuid user_id FK
        uuid goal_id FK
        numeric amount
        varchar note
        date occurred_on
    }
    recurring_items {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar direction
        numeric amount
        varchar amount_type
        uuid category_id FK
        varchar income_type
        uuid wallet_id FK
        varchar frequency
        smallint due_day
        smallint due_month
        date start_date
        date end_date
        varchar reminder_offsets
        bool active
    }
    savings_goals {
        uuid id PK
        uuid user_id FK
        varchar name
        numeric target_amount
        date start_date
        date deadline
        varchar image_key
        timestamptz achieved_at
    }
    smart_entry_corrections {
        uuid id PK
        uuid user_id FK
        varchar input_text
        uuid predicted_category_id FK
        uuid category_id FK
        varchar source
    }
    sync_receipts {
        uuid id PK
        uuid user_id FK
        uuid client_id
        varchar outcome
        uuid transaction_id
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
    wallets {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar type
        numeric opening_balance
        bool archived
    }
```

## Shared expenses (E06)

```mermaid
erDiagram
    expense_groups ||--o{ group_members : group_id
    expense_groups ||--o{ settlements : group_id
    shared_expenses ||--o{ shared_expense_shares : shared_expense_id
    transactions |o--o{ shared_expense_shares : transaction_id
    expense_groups ||--o{ shared_expenses : group_id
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
        uuid invited_by FK
        timestamptz joined_at
    }
    settlements {
        uuid id PK
        uuid group_id FK
        uuid from_user FK
        uuid to_user FK
        numeric amount
        date settled_on
        varchar note
        uuid created_by FK
    }
    shared_expense_shares {
        uuid id PK
        uuid shared_expense_id FK
        uuid user_id FK
        numeric share_amount
        numeric percent
        uuid transaction_id FK
    }
    shared_expenses {
        uuid id PK
        uuid group_id FK
        uuid paid_by FK
        varchar description
        numeric amount
        date expense_date
        varchar split_type
        uuid created_by FK
    }
```

## Study: semesters, assignments, sessions, materials, progress (E09-E12, E14)

```mermaid
erDiagram
    assignments ||--o{ assignment_status_log : assignment_id
    assignments ||--o{ assignment_subtasks : assignment_id
    study_modules ||--o{ assignments : module_id
    exams ||--o{ exam_topics : exam_id
    study_modules ||--o{ exams : module_id
    study_modules ||--o{ lecture_materials : module_id
    study_modules ||--o{ lecture_slots : module_id
    study_modules ||--o{ module_results : module_id
    assignments |o--o{ study_logs : assignment_id
    study_modules ||--o{ study_logs : module_id
    study_sessions |o--o{ study_logs : session_id
    semesters ||--o{ study_modules : semester_id
    assignments |o--o{ study_sessions : assignment_id
    study_modules ||--o{ study_sessions : module_id
    assignment_status_log {
        uuid id PK
        uuid user_id FK
        uuid assignment_id FK
        varchar from_status
        varchar to_status
        timestamptz changed_at
    }
    assignment_subtasks {
        uuid id PK
        uuid user_id FK
        uuid assignment_id FK
        varchar title
        bool done
        int sort_order
    }
    assignments {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar title
        text description
        timestamptz due_at
        numeric weight
        numeric effort_hours
        smallint difficulty
        varchar status
        timestamptz submitted_at
        numeric marks
        numeric max_marks
        text feedback
        timestamptz graded_at
    }
    exam_topics {
        uuid id PK
        uuid user_id FK
        uuid exam_id FK
        varchar title
        bool covered
        int sort_order
    }
    exams {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar title
        varchar exam_type
        timestamptz starts_at
        int duration_minutes
        varchar venue
        numeric weight
        numeric marks
        numeric max_marks
        text notes
    }
    grade_scale {
        uuid id PK
        uuid user_id FK
        varchar letter
        numeric min_mark
        numeric points
    }
    lecture_materials {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar title
        varchar kind
        varchar file_key
        varchar file_name
        varchar content_type
        bigint size_bytes
        smallint week_no
        text notes
    }
    lecture_slots {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        smallint day_of_week
        time start_time
        time end_time
        varchar type
        varchar venue
        varchar link
        bool fixed
    }
    module_results {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar letter
        numeric points
        numeric mark
    }
    semesters {
        uuid id PK
        uuid user_id FK
        varchar name
        date start_date
        date end_date
        bool active
        bool archived
    }
    study_logs {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        uuid session_id FK
        uuid assignment_id FK
        timestamptz started_at
        int duration_minutes
        varchar source
        int pomodoros
        smallint focus_rating
        text notes
    }
    study_modules {
        uuid id PK
        uuid user_id FK
        uuid semester_id FK
        varchar code
        varchar name
        numeric credits
        varchar lecturer
        varchar color
    }
    study_sessions {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        uuid assignment_id FK
        varchar title
        timestamptz planned_start
        int planned_minutes
        varchar status
        text notes
    }
```

## Flashcards, quizzes, note search and planner (E12, E13, E24)

```mermaid
erDiagram
    lecture_materials ||--o{ document_chunks : material_id
    study_modules ||--o{ document_chunks : module_id
    study_modules |o--o{ flashcard_decks : module_id
    flashcards ||--o{ flashcard_reviews : card_id
    flashcard_decks ||--o{ flashcards : deck_id
    lecture_materials ||--o{ material_indexes : material_id
    quiz_attempts ||--o{ quiz_answers : attempt_id
    quiz_questions ||--o{ quiz_answers : question_id
    study_modules ||--o{ quiz_attempts : module_id
    quizzes ||--o{ quiz_attempts : quiz_id
    document_chunks |o--o{ quiz_questions : chunk_id
    lecture_materials |o--o{ quiz_questions : material_id
    quizzes ||--o{ quiz_questions : quiz_id
    study_modules ||--o{ quizzes : module_id
    study_modules ||--o{ study_plan_blocks : module_id
    study_sessions |o--o{ study_plan_blocks : session_id
    document_chunks {
        uuid id PK
        uuid user_id FK
        uuid material_id FK
        uuid module_id FK
        int seq
        int page_from
        int page_to
        text content
        int token_count
        vector embedding
    }
    flashcard_decks {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar name
        text description
    }
    flashcard_reviews {
        uuid id PK
        uuid user_id FK
        uuid card_id FK
        varchar rating
        int interval_days
        numeric ease_factor
        timestamptz reviewed_at
    }
    flashcards {
        uuid id PK
        uuid user_id FK
        uuid deck_id FK
        text front
        text back
        varchar image_key
        numeric ease_factor
        int interval_days
        int repetitions
        date due_date
        timestamptz last_reviewed_at
    }
    material_indexes {
        uuid material_id FK
        uuid user_id FK
        varchar status
        int pages
        int chunks
        varchar error
        timestamptz indexed_at
    }
    planner_settings {
        uuid user_id FK
        varchar preferred_windows
        int max_minutes_per_day
        int block_minutes
        int break_minutes
        int horizon_days
        bool include_weekends
        bool auto_replan
        timestamptz last_replan_at
        varchar last_replan_reason
    }
    quiz_answers {
        uuid id PK
        uuid user_id FK
        uuid attempt_id FK
        uuid question_id FK
        text given
        int choice_index
        bool correct
        varchar marked_by
        text feedback
    }
    quiz_attempts {
        uuid id PK
        uuid user_id FK
        uuid quiz_id FK
        uuid module_id FK
        int correct
        int total
        numeric score
        timestamptz completed_at
    }
    quiz_questions {
        uuid id PK
        uuid user_id FK
        uuid quiz_id FK
        int seq
        varchar kind
        text prompt
        jsonb options
        int correct_index
        text answer
        text explanation
        varchar topic
        uuid chunk_id FK
        uuid material_id FK
        varchar source_title
        int page
    }
    quizzes {
        uuid id PK
        uuid user_id FK
        uuid module_id FK
        varchar title
        varchar topic
        varchar difficulty
        varchar generated_by
        int question_count
    }
    study_plan_blocks {
        uuid id PK
        uuid user_id FK
        varchar item_type
        uuid item_id
        uuid module_id FK
        varchar title
        timestamptz start_at
        timestamptz end_at
        varchar status
        bool locked
        uuid session_id FK
        numeric priority
        numeric penalty
        varchar reason
    }
```

## Work (E15, E16)

```mermaid
erDiagram
    projects |o--o{ meetings : project_id
    projects |o--o{ time_entries : project_id
    work_tasks |o--o{ time_entries : task_id
    work_tasks ||--o{ work_task_tags : task_id
    work_tasks |o--o{ work_tasks : parent_id
    projects |o--o{ work_tasks : project_id
    meetings {
        uuid id PK
        uuid user_id FK
        uuid project_id FK
        varchar title
        timestamptz starts_at
        timestamptz ends_at
        varchar location
        varchar link
        text notes
        int reminder_minutes
        timestamptz reminded_at
    }
    projects {
        uuid id PK
        uuid user_id FK
        varchar name
        text description
        varchar color
        date deadline
        bool archived
    }
    time_entries {
        uuid id PK
        uuid user_id FK
        uuid task_id FK
        uuid project_id FK
        varchar description
        timestamptz started_at
        timestamptz ended_at
        varchar source
    }
    work_shifts {
        uuid id PK
        uuid user_id FK
        varchar title
        smallint days_mask
        time start_time
        time end_time
        date from_date
        date to_date
        varchar location
        bool fixed
        varchar color
    }
    work_task_tags {
        uuid task_id FK
        varchar tag
    }
    work_tasks {
        uuid id PK
        uuid user_id FK
        uuid project_id FK
        uuid parent_id FK
        varchar title
        text description
        varchar priority
        varchar status
        timestamptz due_at
        int estimate_minutes
        bool important
        bool urgent
        int sort_order
        timestamptz completed_at
    }
    workload_settings {
        uuid id PK
        uuid user_id FK
        int weekly_limit_hours
    }
```

## Personal (E17)

```mermaid
erDiagram
    habits ||--o{ habit_checkins : habit_id
    personal_lists ||--o{ personal_list_items : list_id
    routines ||--o{ routine_instances : routine_id
    routine_instances ||--o{ routine_step_checks : instance_id
    routine_steps ||--o{ routine_step_checks : step_id
    routines ||--o{ routine_steps : routine_id
    transactions |o--o{ shopping_items : transaction_id
    habit_checkins {
        uuid id PK
        uuid user_id FK
        uuid habit_id FK
        date date
    }
    habits {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar color
        smallint target_per_week
        bool archived
    }
    personal_list_items {
        uuid id PK
        uuid user_id FK
        uuid list_id FK
        varchar text
        varchar note
        bool done
    }
    personal_lists {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar icon
    }
    personal_tasks {
        uuid id PK
        uuid user_id FK
        varchar title
        text notes
        varchar category
        date due_date
        time due_time
        int reminder_minutes
        timestamptz reminded_at
        int estimate_minutes
        bool done
        timestamptz completed_at
    }
    routine_instances {
        uuid id PK
        uuid user_id FK
        uuid routine_id FK
        date date
        timestamptz completed_at
    }
    routine_step_checks {
        uuid id PK
        uuid user_id FK
        uuid instance_id FK
        uuid step_id FK
    }
    routine_steps {
        uuid id PK
        uuid user_id FK
        uuid routine_id FK
        varchar title
        int sort_order
    }
    routines {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar time_of_day
        smallint days_mask
        int duration_minutes
        bool active
    }
    shopping_items {
        uuid id PK
        uuid user_id FK
        varchar name
        varchar quantity
        varchar kind
        numeric estimated_price
        bool bought
        timestamptz bought_at
        numeric price
        uuid transaction_id FK
        varchar category_name
    }
```

## Calendar, notifications and Today (E18-E20)

```mermaid
erDiagram
    calendar_events ||--o{ calendar_event_exceptions : event_id
    alarms {
        uuid id PK
        uuid user_id FK
        varchar label
        time alarm_time
        smallint days_mask
        varchar sound
        bool urgent
        bool enabled
        timestamptz next_at
        timestamptz snoozed_until
    }
    calendar_conflict_alerts {
        uuid id PK
        uuid user_id FK
        varchar pair_key
    }
    calendar_event_exceptions {
        uuid id PK
        uuid user_id FK
        uuid event_id FK
        date occurrence_date
        bool cancelled
        timestamptz new_start
        timestamptz new_end
    }
    calendar_events {
        uuid id PK
        uuid user_id FK
        varchar title
        varchar notes
        varchar location
        timestamptz start_at
        timestamptz end_at
        bool all_day
        varchar category
        varchar color
        varchar recurrence
        bool fixed
    }
    calendar_preferences {
        uuid id PK
        uuid user_id FK
        varchar hidden_types
        varchar hidden_modules
        varchar default_view
    }
    notification_preferences {
        uuid id PK
        uuid user_id FK
        bool quiet_enabled
        time quiet_start
        time quiet_end
        bool daily_summary
        time summary_time
        date last_summary_on
    }
    notification_type_settings {
        uuid id PK
        uuid user_id FK
        varchar type
        bool enabled
        bool push
        bool email
    }
    notifications {
        uuid id PK
        uuid user_id FK
        varchar type
        varchar severity
        varchar title
        varchar message
        varchar link
        timestamptz read_at
        varchar source_type
        uuid source_id
    }
    push_server_keys {
        smallint id PK
        varchar public_key
        varchar private_key
    }
    push_subscriptions {
        uuid id PK
        uuid user_id FK
        varchar endpoint
        varchar p256dh
        varchar auth
        varchar device
    }
    reminders {
        uuid id PK
        uuid user_id FK
        varchar item_id
        varchar title
        int offset_minutes
        timestamptz event_at
        timestamptz fire_at
        timestamptz last_event_at
        timestamptz snoozed_until
    }
    today_pins {
        uuid id PK
        uuid user_id FK
        varchar item_id
    }
```

## Insights, life balance and assistant (E21, E23, E26, E27)

```mermaid
erDiagram
    assistant_messages |o--o{ assistant_actions : message_id
    insight_rules ||--o{ insight_rule_settings : rule_code
    insight_rules ||--o{ insights : rule_code
    ai_cache {
        varchar key
        uuid user_id FK
        text reply
        timestamptz expires_at
    }
    ai_usage {
        uuid user_id FK
        date day
        int requests
        int cached
    }
    assistant_actions {
        uuid id PK
        uuid user_id FK
        uuid message_id FK
        varchar kind
        jsonb payload
        varchar summary
        varchar status
        uuid result_id
        timestamptz decided_at
    }
    assistant_messages {
        uuid id PK
        uuid user_id FK
        varchar role
        text content
        varchar source
        jsonb tools
    }
    insight_rule_settings {
        uuid id PK
        uuid user_id FK
        varchar rule_code FK
        bool enabled
    }
    insight_rules {
        varchar code
        varchar type
        varchar name
        varchar description
        varchar fact_source
        varchar condition
        varchar params
        varchar severity
        varchar critical_when
        varchar title_template
        varchar message_template
        varchar reason_template
        varchar action_kind
        varchar action_label
        varchar action_link
        bool enabled
    }
    insights {
        uuid id PK
        uuid user_id FK
        varchar rule_code FK
        varchar type
        varchar severity
        varchar title
        varchar message
        varchar friendly_message
        varchar reason
        text snapshot
        varchar action_kind
        varchar action_label
        varchar action_link
        varchar dedupe_key
        varchar status
        bool useful
        timestamptz resolved_at
    }
    life_balance_scores {
        uuid id PK
        uuid user_id FK
        date week_start
        int financial
        int productivity
        int learning
        int wellbeing
        int score
        jsonb details
        timestamptz computed_at
    }
    life_balance_settings {
        uuid user_id FK
        int financial
        int productivity
        int learning
        int wellbeing
    }
```

## Refresh this document

After a new migration, compare the tables with `docker compose exec dayora psql -U dayora -d dayora -c '\dt'` and add the
new ones here. `ddl-auto: validate` stops the application at start when an entity and its table do not match.
