variable "region" {
  description = "AWS region. AWS Academy only allows us-east-1 and us-west-2; the vockey key pair exists only in us-east-1."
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

variable "admin_cidrs" {
  description = "Administrator public IP ranges allowed to SSH into the bastion, for example [\"190.10.20.30/32\"]. Comes from the GitHub secret ADMIN_CIDRS (TF_VAR_admin_cidrs). Sensitive: never printed in the public logs."
  type        = list(string)
  sensitive   = true
}

variable "key_name" {
  description = "EC2 key pair of the lab."
  type        = string
  default     = "vockey"
}

variable "instance_profile_name" {
  description = "Instance profile created by AWS Academy (it holds LabRole)."
  type        = string
  default     = "LabInstanceProfile"
}

variable "nat_mode" {
  description = "instance (NAT instance, about 4 USD per month) or gateway (NAT Gateway, about 33 USD per month)."
  type        = string
  default     = "instance"
}
