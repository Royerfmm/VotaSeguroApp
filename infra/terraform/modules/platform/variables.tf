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
  sensitive   = true
}

variable "services" {
  description = "Microservices deployed as Docker containers."
  type        = list(string)
}

variable "databases" {
  description = "Database of each microservice (containers on the data host)."
  type = map(object({
    engine   = string
    database = string
    username = string
  }))
}

variable "sizing" {
  description = "Instance types and host counts of the environment."
  type = object({
    bastion_instance_type = string
    nat_instance_type     = string
    data_instance_type    = string
    data_volume_size      = number
    app_instance_type     = string
    app_min_size          = number
    app_desired_capacity  = number
    app_max_size          = number

    # Optional: QA keeps the defaults.
    app_cpu_target                = optional(number, 60)
    app_health_check_type         = optional(string, "EC2")
    app_health_check_grace_period = optional(number, 300)
    app_unhealthy_threshold       = optional(number, 3)
  })
}

variable "safeguards" {
  description = "Protections for environments with real data (PROD): termination protection of the data host, daily database backups kept backup_retention_days days (0: no backups) and CloudWatch alarms."
  type = object({
    data_host_termination_protection = optional(bool, false)
    backup_retention_days            = optional(number, 0)
    alarms                           = optional(bool, false)
  })
  default = {}
}

variable "throttling" {
  description = "API Gateway limits."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
}

variable "compose_version" {
  description = "Docker Compose plugin version installed on the hosts."
  type        = string
  default     = "v5.7.1"
}

variable "tracing_sampling_probability" {
  description = "Share of requests traced by the microservices."
  type        = string
  default     = "1.0"
}

variable "qa_automation_account" {
  description = "Creates the administrator account the automated tests of the pipeline use (only for QA)."
  type        = bool
  default     = false
}

variable "secret_recovery_days" {
  type    = number
  default = 0
}

variable "log_retention_days" {
  type    = number
  default = 7
}
