variable "environment" {
  description = "Environment whose state bucket is created: qa or prod. Each one lives in its own AWS Academy lab."
  type        = string

  validation {
    condition     = contains(["qa", "prod"], var.environment)
    error_message = "environment must be qa or prod."
  }
}

variable "region" {
  description = "AWS region. AWS Academy only allows us-east-1 and us-west-2."
  type        = string
  default     = "us-east-1"

  validation {
    condition     = contains(["us-east-1", "us-west-2"], var.region)
    error_message = "AWS Academy only allows us-east-1 and us-west-2."
  }
}

variable "owner" {
  description = "Owner tag value."
  type        = string
  default     = "RoyerMoreno"
}

variable "repository" {
  description = "Repository tag value."
  type        = string
  default     = "github.com/Royerfmm/VotaSeguroApp"
}
