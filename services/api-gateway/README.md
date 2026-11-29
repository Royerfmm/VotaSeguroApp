# api-gateway

Single entry point of the backend (port 8080), built with Spring Cloud Gateway. It routes `/v1/**` to the
microservices and applies CORS, JWT validation, the single session rule, rate limits and circuit breakers.

## Configuration

| Variable                      | Description                         |
|-------------------------------|-------------------------------------|
| `AUTH_SERVICE_URL`            | Auth service URL                    |
| `VOTER_REGISTRY_SERVICE_URL`  | Voter registry service URL          |
| `VOTING_DISTRICT_SERVICE_URL` | Voting district service URL         |
| `CORS_ALLOWED_ORIGINS`        | Allowed web origins (comma-separated) |
| `AUTH_JWT_SECRET`             | JWT signing key (required)          |

## Run and test

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test
```
