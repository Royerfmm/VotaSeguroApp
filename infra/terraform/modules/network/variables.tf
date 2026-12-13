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

variable "tags" {
  description = "Extra tags for the resources of this module."
  type        = map(string)
  default     = {}
}
