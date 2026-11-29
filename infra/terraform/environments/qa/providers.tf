provider "aws" {
  region = var.region

  # Cost allocation tags: every resource of this environment carries them, so its cost can be filtered and
  # estimated (Tag Editor, Resource Groups, Cost Explorer when available). Modules add Component and Service.
  default_tags {
    tags = {
      Project     = "VotaSeguro"
      Environment = "qa"
      ManagedBy   = "Terraform"
      Owner       = var.owner
      CostCenter  = "votaseguro-qa"
      Repository  = "github.com/Royerfmm/VotaSeguroApp"
    }
  }
}
