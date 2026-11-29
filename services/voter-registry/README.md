# voter-registry

Voter registry service (port 8082, PostgreSQL). Registers, searches and edits voters, imports them in bulk
(CSV, TXT, XLSX) and lets each voter read and update their own contact data. Hexagonal architecture.

## Main endpoints

| Method | Path                                   | Description                         |
|--------|----------------------------------------|-------------------------------------|
| POST   | `/v1/voters`                           | Register a voter                    |
| GET    | `/v1/voters`                           | Search voters (paginated)           |
| GET    | `/v1/voters/by-national-id/{id}`       | Find a voter by national id         |
| POST   | `/v1/voters/imports`                   | Bulk import                         |
| GET    | `/v1/voters/me`                        | The signed-in voter's own record    |

Full API documentation: `/swagger-ui.html` with the `dev` profile.

## Configuration

| Variable                                   | Description                    |
|--------------------------------------------|--------------------------------|
| `VOTER_REGISTRY_DB_HOST`, `VOTER_REGISTRY_DB_PORT`, `VOTER_REGISTRY_DB_NAME`, `VOTER_REGISTRY_DB_USER`, `VOTER_REGISTRY_DB_PASSWORD` | PostgreSQL connection |
| `AUTH_JWT_SECRET`                          | JWT signing key (required)     |
| `AUTH_SERVICE_URL`                         | Auth service URL               |
| `VOTING_DISTRICT_SERVICE_URL`              | Voting district service URL    |

## Run and test

```bash
docker compose -f ../../compose.dev.yml up -d voter-registry-db
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test   # requires Docker (Testcontainers)
```
