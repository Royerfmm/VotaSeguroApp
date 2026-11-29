CREATE TABLE polling_places (
    id       UUID         PRIMARY KEY,
    code     VARCHAR(20)  NOT NULL UNIQUE,
    name     VARCHAR(150) NOT NULL,
    address  VARCHAR(255) NOT NULL,
    canton   VARCHAR(100) NOT NULL,
    province VARCHAR(100) NOT NULL
);
