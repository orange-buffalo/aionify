CREATE TABLE browser_session (
    id VARCHAR(36) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX browser_session_user_idx ON browser_session(user_id);
CREATE INDEX browser_session_expiry_idx ON browser_session(expires_at);

-- Existing cookies have no issuing session. Require sign-in once on upgrade.
DELETE FROM remember_me_token;
ALTER TABLE remember_me_token ADD COLUMN session_id VARCHAR(36) NOT NULL REFERENCES browser_session(id) ON DELETE CASCADE;
CREATE INDEX remember_me_session_idx ON remember_me_token(session_id);

-- Out-of-band role changes must invalidate remembered devices as well as signed roles.
CREATE FUNCTION revoke_sessions_on_role_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM browser_session WHERE user_id = NEW.id;
    RETURN NEW;
END
$$;
CREATE TRIGGER app_user_role_changed AFTER UPDATE OF is_admin ON app_user
    FOR EACH ROW WHEN (OLD.is_admin IS DISTINCT FROM NEW.is_admin)
    EXECUTE FUNCTION revoke_sessions_on_role_change();
