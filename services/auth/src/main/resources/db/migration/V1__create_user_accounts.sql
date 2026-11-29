CREATE TABLE user_accounts (
    id            UUID         PRIMARY KEY,
    username      VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(30)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_user_accounts_role
        CHECK (role IN ('VOTER', 'POLLING_OFFICER', 'ANALYST', 'ADMINISTRATOR', 'AUDITOR'))
);
