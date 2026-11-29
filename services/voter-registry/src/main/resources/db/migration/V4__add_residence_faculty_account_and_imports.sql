-- Sprint 1 adjustments: structured residence (INEC parish), UCE faculty, account status in the auth service,
-- optional polling place assignment (automatic from Sprint 2) and bulk imports.

CREATE TABLE voter_imports (
    id             UUID         PRIMARY KEY,
    file_name      VARCHAR(255) NOT NULL,
    total_rows     INTEGER      NOT NULL CHECK (total_rows >= 0),
    imported_rows  INTEGER      NOT NULL CHECK (imported_rows >= 0),
    rejected_rows  INTEGER      NOT NULL CHECK (rejected_rows >= 0),
    created_by     VARCHAR(100) NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE voter_import_errors (
    id          BIGSERIAL    PRIMARY KEY,
    import_id   UUID         NOT NULL REFERENCES voter_imports (id) ON DELETE CASCADE,
    line_number INTEGER      NOT NULL,
    field       VARCHAR(50)  NOT NULL,
    code        VARCHAR(40)  NOT NULL,
    message     VARCHAR(255) NOT NULL
);

CREATE INDEX idx_voter_import_errors_import ON voter_import_errors (import_id, line_number);

ALTER TABLE voters
    ADD COLUMN parish_code       VARCHAR(6),
    ADD COLUMN main_street       VARCHAR(150),
    ADD COLUMN secondary_street  VARCHAR(150),
    ADD COLUMN house_number      VARCHAR(20),
    ADD COLUMN address_reference VARCHAR(255),
    ADD COLUMN faculty_code      VARCHAR(10),
    ADD COLUMN active            BOOLEAN      NOT NULL DEFAULT TRUE,
    ADD COLUMN account_status    VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    ADD COLUMN import_id         UUID         REFERENCES voter_imports (id),
    ADD CONSTRAINT chk_voters_account_status CHECK (account_status IN ('PENDING', 'CREATED', 'FAILED')),
    ADD CONSTRAINT chk_voters_parish_code CHECK (parish_code IS NULL OR parish_code ~ '^[0-9]{6}$');

-- The free-text address of Sprint 1 becomes the main street; parish and the rest are completed by editing.
UPDATE voters SET main_street = LEFT(address, 150) WHERE address IS NOT NULL;
ALTER TABLE voters DROP COLUMN address;

-- The polling place and table are assigned later (automatically from Sprint 2), so both are optional, together.
ALTER TABLE voters ALTER COLUMN polling_place_id DROP NOT NULL;
ALTER TABLE voters ALTER COLUMN table_number DROP NOT NULL;
ALTER TABLE voters ADD CONSTRAINT chk_voters_assignment
    CHECK ((polling_place_id IS NULL) = (table_number IS NULL));

CREATE INDEX idx_voters_account_status ON voters (account_status);
CREATE INDEX idx_voters_faculty ON voters (faculty_code);
CREATE INDEX idx_voters_import ON voters (import_id);
-- Prefix search by national id.
CREATE INDEX idx_voters_national_id_prefix ON voters (national_id varchar_pattern_ops);
