variable "name_prefix" {
  description = "Prefix of every resource name."
  type        = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_id" {
  description = "Public subnet of the bastion."
  type        = string
}

variable "ami_id" {
  type = string
}

variable "instance_type" {
  type    = string
  default = "t3.micro"
}

variable "key_name" {
  description = "EC2 key pair. AWS Academy provides vockey in us-east-1."
  type        = string
}

variable "admin_cidrs" {
  description = "Public IP ranges (CIDR) of the administrators allowed to connect by SSH."
  type        = list(string)
  sensitive   = true

  validation {
    condition     = length(var.admin_cidrs) > 0 && !contains(var.admin_cidrs, "0.0.0.0/0")
    error_message = "Give at least one administrator CIDR; 0.0.0.0/0 is not allowed."
  }
}

variable "instance_profile_name" {
  description = "Instance profile of the bastion (LabInstanceProfile in AWS Academy)."
  type        = string
}

variable "tags" {
  type    = map(string)
  default = {}
}
