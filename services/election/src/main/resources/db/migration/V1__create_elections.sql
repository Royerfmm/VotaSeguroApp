-- Elections. Each one is held on a single voting day (voting_date) with fixed hours, stored as the opening
-- (starts_at) and closing (ends_at) instants. Only DRAFT elections can be edited; the scheduler moves SCHEDULED to OPEN
-- at starts_at and OPEN to CLOSED at ends_at.
CREATE TABLE elections (
    id             UUID          PRIMARY KEY,
    code           VARCHAR(30)   NOT NULL,
    name           VARCHAR(120)  NOT NULL,
    description    VARCHAR(500),
    scope          VARCHAR(20)   NOT NULL,
    faculty_code   VARCHAR(20),
    voting_date    DATE          NOT NULL,
    starts_at      TIMESTAMPTZ   NOT NULL,
    ends_at        TIMESTAMPTZ   NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    transaction_id VARCHAR(64),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version        BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_elections_code UNIQUE (code),
    CONSTRAINT ck_elections_window CHECK (ends_at > starts_at),
    CONSTRAINT ck_elections_scope CHECK (scope IN ('UNIVERSITY', 'FACULTY')),
    CONSTRAINT ck_elections_faculty CHECK ((scope = 'FACULTY') = (faculty_code IS NOT NULL)),
    CONSTRAINT ck_elections_status CHECK (status IN ('DRAFT', 'SCHEDULED', 'OPEN', 'CLOSED', 'CANCELLED'))
);

-- Authorities elected in each election (for example Rector, Dean), in ballot order. A voter picks one candidate
-- per position. The candidate service keeps the position id of each candidate.
CREATE TABLE election_positions (
    id             UUID          PRIMARY KEY,
    election_id    UUID          NOT NULL REFERENCES elections (id) ON DELETE CASCADE,
    name           VARCHAR(80)   NOT NULL,
    display_order  INT           NOT NULL
);

CREATE INDEX idx_election_positions_election ON election_positions (election_id);

-- The scheduler looks for SCHEDULED and OPEN elections by date every 30 seconds.
CREATE INDEX idx_elections_status_starts_at ON elections (status, starts_at);
CREATE INDEX idx_elections_status_ends_at ON elections (status, ends_at);
