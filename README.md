# VotaSeguro

Digital voting platform: Java (Spring Boot) microservices with web, desktop and mobile clients.

| Folder            | Content                                                        |
|-------------------|----------------------------------------------------------------|
| `services/`       | Microservices: api-gateway, auth, voter-registry, voting-district, election, candidate |
| `web/`            | Web console (React) for administrators, analysts and auditors  |
| `desktop/`        | Desktop app (JavaFX) for polling station officers              |
| `mobile/`         | Android app (Kotlin) for voters                                |
| `infra/`          | Terraform (AWS), Lambda authorizer, n8n workflows and scripts  |
| `.github/`        | CI/CD workflows                                                |
| `tools/`          | Helper scripts shared by the monorepo                          |

## Tech stack

Java 21, Spring Boot, PostgreSQL, MySQL, RabbitMQ, n8n, React, JavaFX, Kotlin (Jetpack Compose), Docker,
Docker Compose, Terraform, AWS (ECS, RDS, API Gateway, ECR), GitHub Actions, OpenTelemetry, Turborepo.

## Run locally

Requirements: Docker, JDK 21, Node.js 22.

```bash
cp .env.example .env
docker compose -f compose.dev.yml up -d
```

Then start the services with the `dev` profile (auth, voting-district, voter-registry, election, candidate,
api-gateway). The apps
call only the API gateway at `http://localhost:8080`. See the README of each folder.

## Monorepo

Turborepo runs the build and tests of every workspace (each folder above with a `package.json`).

```bash
npm ci
npm test               # tests of every workspace
npm run affected       # workspaces changed since main
npx turbo run test:ci --filter=@votaseguro/auth
```

CI tests only the workspaces changed by each pull request or push; a manual run tests all of them.

## Conventions

- One database per microservice; services never read another service's database.
- Versioned REST APIs under `/v1`, documented with OpenAPI.
- Every request and event carries an `X-Transaction-Id` header.
- Secrets come from environment variables, never from the repository.
