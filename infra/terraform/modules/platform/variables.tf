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

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile of every EC2 instance (LabInstanceProfile in AWS Academy)."
  type        = string
}

variable "lab_role_name" {
  description = "Existing IAM role for the Lambda authorizer (LabRole in AWS Academy)."
  type        = string
  default     = "LabRole"
}

variable "admin_cidrs" {
  description = "Administrator IP ranges allowed to SSH into the bastion."
  type        = list(string)
  sensitive   = true
}

variable "services" {
  description = "Microservices deployed as ECS services (their images live in ECR)."
  type        = list(string)
}

variable "databases" {
  description = "Database of each microservice (one Amazon RDS instance each)."
  type = map(object({
    engine   = string
    database = string
    username = string
  }))
}

variable "database" {
  description = "Amazon RDS settings shared by the databases of the environment."
  type = object({
    instance_class        = string
    allocated_storage     = number
    backup_retention_days = number
    deletion_protection   = bool
    final_snapshot        = bool
  })
}

variable "sizing" {
  description = "Instance types and host counts of the environment."
  type = object({
    bastion_instance_type = string
    # ECS hosts: one Auto Scaling Group per microservice, with this many instances (1 when not listed).
    service_instance_type   = string
    service_instance_counts = map(number)
    # standard: the hosts slow down when their CPU credits run out; unlimited: they keep full speed and the
    # extra CPU is billed.
    service_cpu_credits = string
    # Memory of each microservice container in MiB: reserved for placement, and hard limit.
    service_memory_reservation = number
    service_memory             = number
    container_insights         = bool
  })
}

variable "throttling" {
  description = "API Gateway limits."
  type = object({
    rate_limit  = number
    burst_limit = number
  })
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
