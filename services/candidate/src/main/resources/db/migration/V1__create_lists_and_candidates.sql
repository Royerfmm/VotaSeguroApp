-- Lists (parties or movements) and their candidates, per election. election_id points to the election service;
-- there is no foreign key across services. A person runs once per election (uk_candidates_election_person) and a
-- list presents at most one candidate per authority (uk_candidates_list_position). position_id is the id of the
-- authority in the election service; position_name is its name when the candidate was added.
CREATE TABLE candidate_lists (
    id             CHAR(36)      NOT NULL PRIMARY KEY,
    election_id    CHAR(36)      NOT NULL,
    name           VARCHAR(120)  NOT NULL,
    acronym        VARCHAR(20),
    ballot_number  INT           NOT NULL,
    color          CHAR(7)       NOT NULL,
    transaction_id VARCHAR(64),
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    version        BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_lists_election_number UNIQUE (election_id, ballot_number),
    CONSTRAINT uk_lists_election_name UNIQUE (election_id, name)
);

CREATE TABLE candidates (
    id             CHAR(36)      NOT NULL PRIMARY KEY,
    list_id        CHAR(36)      NOT NULL,
    election_id    CHAR(36)      NOT NULL,
    position_id    CHAR(36)      NOT NULL,
    position_name  VARCHAR(80)   NOT NULL,
    national_id    CHAR(10)      NOT NULL,
    first_names    VARCHAR(100)  NOT NULL,
    last_names     VARCHAR(100)  NOT NULL,
    transaction_id VARCHAR(64),
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    version        BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT fk_candidates_list FOREIGN KEY (list_id) REFERENCES candidate_lists (id),
    CONSTRAINT uk_candidates_election_person UNIQUE (election_id, national_id),
    CONSTRAINT uk_candidates_list_position UNIQUE (list_id, position_id)
);

CREATE INDEX idx_candidates_election ON candidates (election_id);
