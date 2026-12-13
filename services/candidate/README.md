# candidate

Candidate service (port 8085, MySQL): the lists of an election and their candidates, at most one per authority.
A candidate must be an active voter of the voter registry and can run only once per election. It also serves
the ballot grouped by authority. Hexagonal architecture.

## Main endpoints

| Method | Path                                    | Who                      | Description                        |
|--------|-----------------------------------------|--------------------------|------------------------------------|
| GET    | `/v1/candidate-lists?electionId={id}`   | admin, analyst, auditor  | Lists of an election with candidates |
| POST   | `/v1/candidate-lists`                   | admin                    | Create a list                      |
| PUT    | `/v1/candidate-lists/{id}`              | admin                    | Edit a list                        |
| DELETE | `/v1/candidate-lists/{id}`              | admin                    | Delete a list and its candidates   |
| POST   | `/v1/candidate-lists/{id}/candidates`   | admin                    | Add a candidate by national id     |
| PUT    | `/v1/candidates/{id}`                   | admin                    | Change the authority               |
| DELETE | `/v1/candidates/{id}`                   | admin                    | Remove a candidate                 |
| GET    | `/v1/ballots/{electionId}`              | every role               | Ballot grouped by authority        |

Lists and candidates change only while the election is a draft.

## Configuration

| Variable                                   | Description                    |
|--------------------------------------------|--------------------------------|
| `CANDIDATE_DB_HOST`, `CANDIDATE_DB_PORT`, `CANDIDATE_DB_NAME`, `CANDIDATE_DB_USER`, `CANDIDATE_DB_PASSWORD` | MySQL connection |
| `AUTH_JWT_SECRET`                          | JWT signing key (required)     |
| `ELECTION_SERVICE_URL`                     | Election service               |
| `VOTER_REGISTRY_SERVICE_URL`               | Voter registry service         |

## Run and test

```bash
docker compose -f ../../compose.dev.yml up -d candidate-db
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test   # requires Docker (Testcontainers)
```
