# election

Election service (port 8084, PostgreSQL): elections, the authorities each one elects and their life cycle
(draft, scheduled, open, closed, cancelled). Every election is one voting day from 07:00 to 17:00 (Ecuador time);
a scheduler opens and closes it on time. Hexagonal architecture.

## Main endpoints

| Method | Path                               | Who                      | Description                          |
|--------|------------------------------------|--------------------------|--------------------------------------|
| GET    | `/v1/elections`                    | admin, analyst, auditor  | Search by status and text (paged)    |
| GET    | `/v1/elections/current`            | every role               | Scheduled and open elections         |
| GET    | `/v1/elections/{id}`               | every role               | One election with its authorities    |
| POST   | `/v1/elections`                    | admin                    | Create a draft                       |
| PUT    | `/v1/elections/{id}`               | admin                    | Edit a draft (optimistic locking)    |
| POST   | `/v1/elections/{id}/{action}`      | admin                    | `schedule`, `draft`, `cancel`, `close` |

## Configuration

| Variable                                   | Description                                   |
|--------------------------------------------|-----------------------------------------------|
| `ELECTION_DB_HOST`, `ELECTION_DB_PORT`, `ELECTION_DB_NAME`, `ELECTION_DB_USER`, `ELECTION_DB_PASSWORD` | PostgreSQL connection |
| `AUTH_JWT_SECRET`                          | JWT signing key (required)                    |
| `VOTING_DISTRICT_SERVICE_URL`              | Catalog service, to check faculties           |
| `ELECTION_VOTING_DAY_START`, `ELECTION_VOTING_DAY_END`, `ELECTION_TIME_ZONE` | Voting day (07:00, 17:00, America/Guayaquil) |

## Run and test

```bash
docker compose -f ../../compose.dev.yml up -d election-db
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test   # requires Docker (Testcontainers)
```
