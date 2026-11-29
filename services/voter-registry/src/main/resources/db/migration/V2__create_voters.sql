CREATE TABLE voters (
    id               UUID         PRIMARY KEY,
    national_id      VARCHAR(10)  NOT NULL UNIQUE,
    first_name       VARCHAR(100) NOT NULL,
    last_name        VARCHAR(100) NOT NULL,
    birth_date       DATE         NOT NULL,
    email            VARCHAR(150),
    phone            VARCHAR(20),
    address          VARCHAR(255),
    polling_place_id UUID         NOT NULL REFERENCES polling_places (id),
    table_number     INTEGER      NOT NULL CHECK (table_number > 0),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_voters_national_id_digits CHECK (national_id ~ '^[0-9]{10}$')
);

CREATE INDEX idx_voters_polling_place ON voters (polling_place_id);
CREATE INDEX idx_voters_last_name ON voters (last_name, first_name);
