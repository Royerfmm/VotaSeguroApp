# voting-district

Read-only catalog service (port 8083, MySQL): territorial division of Ecuador (INEC province, canton and parish
codes) and university campus data (faculties, buildings and classrooms). Hexagonal architecture.

## Main endpoints

| Method | Path                               | Description                 |
|--------|------------------------------------|-----------------------------|
| GET    | `/v1/provinces`                    | Provinces                   |
| GET    | `/v1/provinces/{code}/cantons`     | Cantons of a province       |
| GET    | `/v1/cantons/{code}/parishes`      | Parishes of a canton        |
| GET    | `/v1/faculties`                    | Faculties                   |
| GET    | `/v1/buildings/{code}/rooms`       | Classrooms of a building    |

## Configuration

| Variable                                   | Description                    |
|--------------------------------------------|--------------------------------|
| `VOTING_DISTRICT_DB_HOST`, `VOTING_DISTRICT_DB_PORT`, `VOTING_DISTRICT_DB_NAME`, `VOTING_DISTRICT_DB_USER`, `VOTING_DISTRICT_DB_PASSWORD` | MySQL connection |
| `AUTH_JWT_SECRET`                          | JWT signing key (required)     |

## Run and test

```bash
docker compose -f ../../compose.dev.yml up -d voting-district-db
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test   # requires Docker (Testcontainers)
```
