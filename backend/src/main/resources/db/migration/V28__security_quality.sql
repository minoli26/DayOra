-- E29 Files of deleted accounts. A row stays until object storage confirmed the deletion.
CREATE TABLE pending_file_deletions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id   UUID        NOT NULL UNIQUE, -- no foreign key: the account is already gone
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- E29-05 Missing indexes on user and date
CREATE INDEX ix_goal_contributions_user_date ON goal_contributions (user_id, occurred_on DESC);
CREATE INDEX ix_habit_checkins_user_date ON habit_checkins (user_id, date DESC);
CREATE INDEX ix_flashcard_reviews_user_date ON flashcard_reviews (user_id, reviewed_at DESC);
CREATE INDEX ix_work_tasks_user_due ON work_tasks (user_id, due_at) WHERE due_at IS NOT NULL;
CREATE INDEX ix_budget_alerts_user ON budget_alerts (user_id, period_start DESC);
CREATE INDEX ix_shared_expense_shares_user ON shared_expense_shares (user_id);
CREATE INDEX ix_shared_expenses_paid_by ON shared_expenses (paid_by);
CREATE INDEX ix_settlements_from ON settlements (from_user);
CREATE INDEX ix_settlements_to ON settlements (to_user);
