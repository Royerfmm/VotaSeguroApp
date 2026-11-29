# auth

Authentication service (port 8081, PostgreSQL). Issues role-based JWTs, manages accounts and sessions (one
session per account and client type) and publishes account events to RabbitMQ. Hexagonal architecture.

## Main endpoints

| Method | Path                                   | Description                       |
|--------|----------------------------------------|-----------------------------------|
| POST   | `/v1/auth/login`                       | Sign in and get an access token   |
| POST   | `/v1/auth/logout`                      | End the session                   |
| POST   | `/v1/auth/sessions/current/refresh`    | New token for the current session |
| POST   | `/v1/auth/password`                    | Change the password               |
| POST   | `/v1/auth/accounts`                    | Create a voter account (admin)    |

Full API documentation: `/swagger-ui.html` with the `dev` profile.

## Configuration

| Variable                                   | Description                    |
|--------------------------------------------|--------------------------------|
| `AUTH_DB_HOST`, `AUTH_DB_PORT`, `AUTH_DB_NAME`, `AUTH_DB_USER`, `AUTH_DB_PASSWORD` | PostgreSQL connection |
| `AUTH_JWT_SECRET`                          | JWT signing key (required)     |
| `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | Message broker      |

## Run and test

```bash
docker compose -f ../../compose.dev.yml up -d auth-db rabbitmq
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw test   # requires Docker (Testcontainers)
```
