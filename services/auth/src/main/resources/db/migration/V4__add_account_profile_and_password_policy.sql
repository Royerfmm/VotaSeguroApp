-- Contact data for the welcome e-mail and the temporary password policy.
ALTER TABLE user_accounts
    ADD COLUMN email                VARCHAR(150),
    ADD COLUMN full_name            VARCHAR(200),
    ADD COLUMN must_change_password BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN password_changed_at  TIMESTAMPTZ,
    ADD COLUMN welcome_status       VARCHAR(20) NOT NULL DEFAULT 'NOT_APPLICABLE',
    ADD CONSTRAINT chk_user_accounts_welcome_status
        CHECK (welcome_status IN ('NOT_APPLICABLE', 'QUEUED', 'FAILED'));
