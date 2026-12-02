# Terraform

AWS infrastructure for the QA and PROD environments, built from the same modules. Each environment lives in its
own AWS account.

| Folder           | Content                                                                 |
|------------------|-------------------------------------------------------------------------|
| `bootstrap/`     | S3 bucket for the remote state                                          |
| `modules/`       | network, bastion, data-host, app-cluster, load-balancer, api-gateway, ecr, secrets, config-bucket, web-hosting, s3-bucket, platform |
| `environments/`  | `qa` and `prod` root configurations                                     |

Each environment: VPC over two availability zones, a data host that runs the databases and RabbitMQ with Docker
Compose, application hosts in an Auto Scaling Group that run the microservices with Docker Compose, an internal
ALB behind API Gateway, ECR, Secrets Manager and an S3 bucket for the web app. The Compose files are in
`infra/compose/`. All resources carry the tags `Project`, `Environment`, `CostCenter`, `Component` and `Service`.

## Usage

Requires Terraform 1.10 or later. The state is stored in S3 with native locking (`use_lockfile`).

```bash
terraform -chdir=bootstrap apply -var environment=qa
terraform -chdir=environments/qa init -backend-config="bucket=votaseguro-qa-tfstate-<account_id>"
terraform -chdir=environments/qa apply
```

In CI the `Terraform` workflow plans on pull requests, applies QA from `develop` and PROD from `main`.

## PROD safeguards

PROD uses the same modules with more capacity and protection (`environments/prod/main.tf`): five application
hosts replaced when the load balancer sees them unhealthy, daily database dumps in the bucket
`votaseguro-prod-backups-<account_id>` (kept 14 days), termination protection on the data host and CloudWatch
alarms. To destroy PROD, first set `data_host_termination_protection = false` and apply.

Restore a dump on the data host (through the bastion), for example `auth-db` (also `voter-registry-db`):

```bash
cd /opt/votaseguro/data
aws s3 cp s3://votaseguro-prod-backups-<account_id>/<yyyy-mm-dd>/auth-db.sql.gz - | gunzip \
  | sudo docker compose exec -T auth-db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
aws s3 cp s3://votaseguro-prod-backups-<account_id>/<yyyy-mm-dd>/voting-district-db.sql.gz - | gunzip \
  | sudo docker compose exec -T voting-district-db sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -u root "$MYSQL_DATABASE"'
```
