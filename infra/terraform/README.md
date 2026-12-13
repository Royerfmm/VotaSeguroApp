# Terraform

AWS infrastructure for the QA and PROD environments, built from the same modules. Each environment lives in its
own AWS account.

| Folder           | Content                                                                 |
|------------------|-------------------------------------------------------------------------|
| `bootstrap/`     | S3 bucket for the remote state                                          |
| `modules/`       | network, bastion, rds, ecs-cluster, support-services, load-balancer, api-gateway, ecr, secrets, config-bucket, web-hosting, platform |
| `environments/`  | `qa` and `prod` root configurations                                     |

Each environment: VPC over two availability zones with a NAT Gateway, one Amazon RDS instance per microservice
(PostgreSQL or MySQL), an Amazon ECS cluster with one Auto Scaling Group of EC2 hosts per microservice, RabbitMQ,
n8n, Mailpit and Grafana LGTM on Fargate behind an internal NLB, an internal ALB (one target group per
microservice, routed by path) behind API Gateway with a Lambda authorizer (`infra/lambda/session-authorizer`),
ECR, Secrets Manager and an S3 bucket for the web app. The `api-gateway` microservice only runs locally. All resources carry the tags `Project`, `Environment`, `CostCenter`, `Component` and `Service`.

## Usage

Requires Terraform 1.10 or later. The state is stored in S3 with native locking (`use_lockfile`).

```bash
terraform -chdir=bootstrap apply -var environment=qa
terraform -chdir=environments/qa init -backend-config="bucket=votaseguro-qa-tfstate-<account_id>"
terraform -chdir=environments/qa apply
```

In CI the `Terraform` workflow plans on pull requests, applies QA from `develop` and PROD from `main`.
