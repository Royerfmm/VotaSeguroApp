# Remote state in the S3 bucket created by infra/terraform/bootstrap in the PROD lab.
# The bucket name includes the account id, so it is passed at init time:
#   terraform init -backend-config="bucket=votaseguro-prod-tfstate-<account_id>"
# (infra/scripts/terraform-init.ps1 and the GitHub workflows compute it).
terraform {
  backend "s3" {
    key          = "prod/terraform.tfstate"
    region       = "us-east-1"
    encrypt      = true
    use_lockfile = true
  }
}
