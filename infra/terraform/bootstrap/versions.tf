terraform {
  # 1.10 or later is required for S3 native state locking (use_lockfile), so no DynamoDB table is needed.
  required_version = ">= 1.10.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

provider "aws" {
  region = var.region

  # Every resource created here carries the cost allocation tags of its environment.
  default_tags {
    tags = {
      Project     = "VotaSeguro"
      Environment = var.environment
      ManagedBy   = "Terraform"
      Owner       = var.owner
      CostCenter  = "votaseguro-${var.environment}"
      Repository  = var.repository
      Component   = "terraform-state"
    }
  }
}
