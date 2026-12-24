-- Final audit F-05: every login is a session. The access tokens of a session carry its id, so logging out or changing the
-- password ends them at once instead of after some minutes. Rotated refresh tokens keep the id of their session.
ALTER TABLE refresh_tokens ADD COLUMN session_id UUID NOT NULL DEFAULT gen_random_uuid();
CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (session_id);

-- Expired tokens are removed every night.
CREATE INDEX ix_refresh_tokens_expires ON refresh_tokens (expires_at);
