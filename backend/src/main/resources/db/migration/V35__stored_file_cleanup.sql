-- E29-03 / E12-01 Files in object storage that no row uses any more.
-- Rows with a file also disappear through ON DELETE CASCADE (a deleted module takes its lecture notes and flashcards
-- with it), which only the database sees. The key is queued in the same transaction, so a rolled back change keeps
-- its file; a job deletes the queued files and tries again while storage can't be reached.
CREATE TABLE stored_file_deletions (
    file_key   VARCHAR(500) PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE FUNCTION queue_file_deletion() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    old_key TEXT := to_jsonb(OLD) ->> TG_ARGV[0];
    new_key TEXT := CASE WHEN TG_OP = 'UPDATE' THEN to_jsonb(NEW) ->> TG_ARGV[0] END;
BEGIN
    IF old_key IS NOT NULL AND old_key IS DISTINCT FROM new_key THEN
        INSERT INTO stored_file_deletions (file_key) VALUES (old_key) ON CONFLICT DO NOTHING;
    END IF;
    RETURN NULL;
END $$;

CREATE TRIGGER trg_transactions_file AFTER DELETE OR UPDATE OF receipt_key ON transactions
    FOR EACH ROW EXECUTE FUNCTION queue_file_deletion('receipt_key');
CREATE TRIGGER trg_savings_goals_file AFTER DELETE OR UPDATE OF image_key ON savings_goals
    FOR EACH ROW EXECUTE FUNCTION queue_file_deletion('image_key');
CREATE TRIGGER trg_flashcards_file AFTER DELETE OR UPDATE OF image_key ON flashcards
    FOR EACH ROW EXECUTE FUNCTION queue_file_deletion('image_key');
CREATE TRIGGER trg_lecture_materials_file AFTER DELETE OR UPDATE OF file_key ON lecture_materials
    FOR EACH ROW EXECUTE FUNCTION queue_file_deletion('file_key');
