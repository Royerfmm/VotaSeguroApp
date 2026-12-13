variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private app subnets of the hosts and tasks (two availability zones)."
  type        = list(string)
}

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile of the ECS hosts (LabInstanceProfile in AWS Academy)."
  type        = string
}

variable "lab_role_name" {
  description = "Existing role used as task execution role and task role (LabRole in AWS Academy)."
  type        = string
  default     = "LabRole"
}

variable "bastion_security_group_id" {
  type = string
}

variable "alb_security_group_id" {
  type = string
}

variable "target_group_arns" {
  description = "Target group of each microservice in the internal load balancer."
  type        = map(string)
}

variable "listener_ids" {
  description = "Listeners of the load balancer (only used to create the ECS services after them)."
  type        = list(string)
}

variable "image_registry" {
  description = "ECR registry of the images (account.dkr.ecr.region.amazonaws.com)."
  type        = string
}

variable "image_tag" {
  description = "Image tag deployed by the pipeline."
  type        = string
}

variable "services" {
  description = "Microservices: port, hosts and memory (MiB), plus their environment variables and secrets (ARN or ARN:json-key::)."
  type = map(object({
    port               = number
    instance_type      = string
    instance_count     = number
    memory_reservation = number
    memory             = number
    environment        = map(string)
    secrets            = map(string)
  }))
}

variable "cpu_credits" {
  description = "CPU credit mode of the burstable hosts: standard or unlimited."
  type        = string
  default     = "standard"

  validation {
    condition     = contains(["standard", "unlimited"], var.cpu_credits)
    error_message = "cpu_credits must be standard or unlimited."
  }
}

variable "container_insights" {
  description = "CloudWatch Container Insights (extra metrics, extra cost)."
  type        = bool
  default     = false
}

variable "log_retention_days" {
  type    = number
  default = 7
}

variable "tags" {
  type    = map(string)
  default = {}
}
