-- An account can hold several roles: a polling officer keeps VOTER so the same person can also vote.
CREATE TABLE account_roles (
    account_id UUID        NOT NULL REFERENCES user_accounts (id) ON DELETE CASCADE,
    role       VARCHAR(30) NOT NULL,
    PRIMARY KEY (account_id, role),
    CONSTRAINT chk_account_roles_role
        CHECK (role IN ('VOTER', 'POLLING_OFFICER', 'ANALYST', 'ADMINISTRATOR', 'AUDITOR'))
);

INSERT INTO account_roles (account_id, role)
SELECT id, role FROM user_accounts;

ALTER TABLE user_accounts DROP CONSTRAINT chk_user_accounts_role;
ALTER TABLE user_accounts DROP COLUMN role;
