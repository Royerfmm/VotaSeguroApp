-- Signed-in sessions. The access token carries the session id in its "sid" claim and is accepted only while
-- the session is open. The partial unique index allows a single open session per account and client type,
-- so two logins at the same moment cannot both succeed.
CREATE TABLE user_sessions (
    id           UUID         PRIMARY KEY,
    account_id   UUID         NOT NULL REFERENCES user_accounts (id) ON DELETE CASCADE,
    client_type  VARCHAR(20)  NOT NULL,
    device_label VARCHAR(100),
    created_at   TIMESTAMPTZ  NOT NULL,
    last_seen_at TIMESTAMPTZ  NOT NULL,
    ended_at     TIMESTAMPTZ,
    end_reason   VARCHAR(20),
    CONSTRAINT chk_user_sessions_client_type CHECK (client_type IN ('WEB', 'DESKTOP', 'MOBILE')),
    CONSTRAINT chk_user_sessions_end_reason
        CHECK (end_reason IS NULL OR end_reason IN ('LOGOUT', 'IDLE', 'ADMIN', 'ACCOUNT_CHANGED'))
);

CREATE UNIQUE INDEX uq_user_sessions_open ON user_sessions (account_id, client_type) WHERE ended_at IS NULL;
CREATE INDEX idx_user_sessions_account ON user_sessions (account_id);
