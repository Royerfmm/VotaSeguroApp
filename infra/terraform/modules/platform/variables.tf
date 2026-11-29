variable "environment" {
  description = "Environment name: qa or prod."
  type        = string
}

variable "vpc_cidr" {
  type = string
}

variable "availability_zones" {
  type = list(string)
}

variable "nat_mode" {
  description = "instance (NAT instance, low cost) or gateway (managed NAT Gateway)."
  type        = string
}

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile of every EC2 instance (LabInstanceProfile in AWS Academy)."
  type        = string
}

variable "admin_cidrs" {
  description = "Administrator IP ranges allowed to SSH into the bastion."
  type        = list(string)
}

variable "services" {
  description = "Microservices deployed as Docker containers."
  type        = list(string)
}

variable "databases" {
  description = "Database of each microservice (containers on the k3s data node)."
  type = map(object({
    engine   = string
    database = string
    username = string
  }))
}

variable "sizing" {
  description = "Instance types and worker counts of the environment."
  type = object({
    bastion_instance_type   = string
    nat_instance_type       = string
    server_instance_type    = string
    data_instance_type      = string
    data_volume_size        = number
    worker_instance_type    = string
    worker_min_size         = number
    worker_desired_capacity = number
    worker_max_size         = number
  })
}

variable "throttling" {
  description = "API Gateway limits."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
}

variable "k3s_version" {
  description = "Exact k3s version; empty means the latest stable."
  type        = string
  default     = ""
}

variable "secret_recovery_days" {
  type    = number
  default = 0
}

variable "log_retention_days" {
  type    = number
  default = 7
}
