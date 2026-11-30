variable "name_prefix" {
  description = "Prefix of every resource name, for example votaseguro-qa."
  type        = string
}

variable "vpc_cidr" {
  description = "CIDR block of the VPC."
  type        = string
}

variable "availability_zones" {
  description = "Two availability zones of the region."
  type        = list(string)

  validation {
    condition     = length(var.availability_zones) == 2
    error_message = "The architecture uses exactly two availability zones."
  }
}

variable "nat_mode" {
  description = "How private subnets reach the internet: instance (low cost NAT instance) or gateway (managed NAT Gateway)."
  type        = string
  default     = "instance"

  validation {
    condition     = contains(["instance", "gateway"], var.nat_mode)
    error_message = "nat_mode must be instance or gateway."
  }
}

variable "nat_instance_type" {
  description = "Instance type of the NAT instance."
  type        = string
  default     = "t3.micro"
}

variable "ami_id" {
  description = "Amazon Linux 2023 AMI used by the NAT instance."
  type        = string
}

variable "tags" {
  description = "Extra tags for the resources of this module."
  type        = map(string)
  default     = {}
}
