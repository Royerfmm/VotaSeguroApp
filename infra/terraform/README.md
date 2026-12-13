# Terraform

AWS infrastructure for the QA and PROD environments, built from the same modules. Each environment lives in its
own AWS account.

| Folder           | Content                                                                 |
|------------------|-------------------------------------------------------------------------|
| `bootstrap/`     | S3 bucket for the remote state                                          |
| `modules/`       | network, bastion, rds, data-host, ecs-cluster, load-balancer, api-gateway, ecr, secrets, config-bucket, web-hosting, platform |
| `environments/`  | `qa` and `prod` root configurations                                     |

Each environment: VPC over two availability zones with a NAT Gateway, one Amazon RDS instance per microservice
(PostgreSQL or MySQL), a data host that runs RabbitMQ, n8n and the observability stack with Docker Compose, an
Amazon ECS cluster with one Auto Scaling Group of EC2 hosts per microservice, an internal ALB (one target group per
microservice) behind API Gateway, ECR, Secrets Manager and an S3 bucket for the web app. The Compose file of the
data host is in `infra/compose/`. All resources carry the tags `Project`, `Environment`, `CostCenter`, `Component` and `Service`.

## Usage

Requires Terraform 1.10 or later. The state is stored in S3 with native locking (`use_lockfile`).

```bash
terraform -chdir=bootstrap apply -var environment=qa
terraform -chdir=environments/qa init -backend-config="bucket=votaseguro-qa-tfstate-<account_id>"
terraform -chdir=environments/qa apply
```

In CI the `Terraform` workflow plans on pull requests, applies QA from `develop` and PROD from `main`.
