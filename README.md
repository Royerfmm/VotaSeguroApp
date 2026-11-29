# VotaSeguro

Digital voting platform: Java (Spring Boot) microservices with web, desktop and mobile clients.

| Folder            | Content                                                        |
|-------------------|----------------------------------------------------------------|
| `services/`       | Microservices: api-gateway, auth, voter-registry, voting-district |
| `web/`            | Web console (React) for administrators, analysts and auditors  |
| `desktop/`        | Desktop app (JavaFX) for polling station officers              |
| `mobile/`         | Android app (Kotlin) for voters                                |
| `infra/`          | Terraform (AWS), Compose files of the servers, n8n workflows and scripts |
| `.github/`        | CI/CD workflows                                                |

## Tech stack

Java 21, Spring Boot, PostgreSQL, MySQL, RabbitMQ, n8n, React, JavaFX, Kotlin (Jetpack Compose), Docker,
Docker Compose, Terraform, AWS, GitHub Actions, OpenTelemetry.

## Run locally

Requirements: Docker, JDK 21, Node.js 22.

```bash
cp .env.example .env
docker compose -f compose.dev.yml up -d
```

Then start the services with the `dev` profile (auth, voting-district, voter-registry, api-gateway). The apps
call only the API gateway at `http://localhost:8080`. See the README of each folder.

## Conventions

- One database per microservice; services never read another service's database.
- Versioned REST APIs under `/v1`, documented with OpenAPI.
- Every request and event carries an `X-Transaction-Id` header.
- Secrets come from environment variables, never from the repository.
