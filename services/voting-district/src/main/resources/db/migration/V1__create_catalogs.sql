-- Territorial division of Ecuador (INEC codes) and the campus of the Universidad Central del Ecuador.
-- Both catalogs are reference data: the application only reads them and they change through migrations.

CREATE TABLE provinces (
    code CHAR(2)     NOT NULL,
    name VARCHAR(80) NOT NULL,
    CONSTRAINT pk_provinces PRIMARY KEY (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE cantons (
    code          CHAR(4)     NOT NULL,
    province_code CHAR(2)     NOT NULL,
    name          VARCHAR(80) NOT NULL,
    CONSTRAINT pk_cantons PRIMARY KEY (code),
    CONSTRAINT fk_cantons_province FOREIGN KEY (province_code) REFERENCES provinces (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_cantons_province ON cantons (province_code);

CREATE TABLE parishes (
    code        CHAR(6)     NOT NULL,
    canton_code CHAR(4)     NOT NULL,
    name        VARCHAR(80) NOT NULL,
    parish_type VARCHAR(5)  NOT NULL,
    CONSTRAINT pk_parishes PRIMARY KEY (code),
    CONSTRAINT fk_parishes_canton FOREIGN KEY (canton_code) REFERENCES cantons (code),
    CONSTRAINT ck_parishes_type CHECK (parish_type IN ('URBAN', 'RURAL'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_parishes_canton ON parishes (canton_code);

CREATE TABLE faculties (
    code VARCHAR(10)  NOT NULL,
    name VARCHAR(150) NOT NULL,
    CONSTRAINT pk_faculties PRIMARY KEY (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE buildings (
    code         VARCHAR(20)  NOT NULL,
    faculty_code VARCHAR(10)  NOT NULL,
    name         VARCHAR(100) NOT NULL,
    CONSTRAINT pk_buildings PRIMARY KEY (code),
    CONSTRAINT fk_buildings_faculty FOREIGN KEY (faculty_code) REFERENCES faculties (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_buildings_faculty ON buildings (faculty_code);

CREATE TABLE rooms (
    code          VARCHAR(30)  NOT NULL,
    building_code VARCHAR(20)  NOT NULL,
    name          VARCHAR(100) NOT NULL,
    capacity      INT          NOT NULL,
    CONSTRAINT pk_rooms PRIMARY KEY (code),
    CONSTRAINT fk_rooms_building FOREIGN KEY (building_code) REFERENCES buildings (code),
    CONSTRAINT ck_rooms_capacity CHECK (capacity > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_rooms_building ON rooms (building_code);
