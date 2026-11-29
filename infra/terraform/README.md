# Terraform

AWS infrastructure for the QA and PROD environments, built from the same modules. Each environment lives in its
own AWS account.

| Folder           | Content                                                                 |
|------------------|-------------------------------------------------------------------------|
| `bootstrap/`     | S3 bucket for the remote state                                          |
| `modules/`       | network, bastion, k3s-cluster, load-balancer, api-gateway, ecr, secrets, web-hosting, platform |
| `environments/`  | `qa` and `prod` root configurations                                     |

Each environment: VPC over two availability zones, k3s cluster on EC2 (workers in an Auto Scaling Group),
internal ALB behind API Gateway, ECR, Secrets Manager and an S3 bucket for the web app. All resources carry the
tags `Project`, `Environment`, `CostCenter`, `Component` and `Service`.

## Usage

Requires Terraform 1.10 or later. The state is stored in S3 with native locking (`use_lockfile`).

```bash
terraform -chdir=bootstrap apply -var environment=qa
terraform -chdir=environments/qa init -backend-config="bucket=votaseguro-qa-tfstate-<account_id>"
terraform -chdir=environments/qa apply
```

In CI the `Terraform` workflow plans on pull requests, applies QA on `main` and applies PROD after approval.
