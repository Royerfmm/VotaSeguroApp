# Compose files of the servers

Docker Compose files used by the QA and PROD servers. Terraform uploads them to the configuration bucket of each
environment and the hosts download them at boot.

| File               | Host                                          | Containers                                         |
|--------------------|-----------------------------------------------|----------------------------------------------------|
| `data/compose.yml` | Data host (one instance, own EBS volume)      | PostgreSQL, MySQL, RabbitMQ, n8n, Mailpit, Grafana |
| `app/compose.yml`  | Application hosts (Auto Scaling Group)        | api-gateway, auth, voter-registry, voting-district |

Secrets are not stored here: the `.env` file of each host is written at boot from AWS Secrets Manager. For local
development use `compose.dev.yml` at the repository root.
