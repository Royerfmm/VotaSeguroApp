variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private subnets of the tasks and the load balancer (two availability zones)."
  type        = list(string)
}

variable "cluster_arn" {
  description = "ECS cluster that runs the Fargate services."
  type        = string
}

variable "lab_role_name" {
  description = "Existing role used as task execution role and task role (LabRole in AWS Academy)."
  type        = string
  default     = "LabRole"
}

variable "secret_arns" {
  description = "ARN of the rabbitmq, n8n and smtp secrets."
  type        = map(string)
}

variable "config_bucket" {
  description = "Bucket with the n8n init scripts and workflows (data/n8n/)."
  type        = string
}

variable "images" {
  description = "Container images of the tools."
  type = object({
    rabbitmq      = string
    n8n           = string
    mailpit       = string
    observability = string
    aws_cli       = string
  })
  default = {
    rabbitmq      = "public.ecr.aws/docker/library/rabbitmq:4.3.8-management"
    n8n           = "n8nio/n8n:2.49.7"
    mailpit       = "axllent/mailpit:v1.34.0"
    observability = "grafana/otel-lgtm:0.41.1"
    aws_cli       = "public.ecr.aws/aws-cli/aws-cli:2.43.7"
  }
}

variable "log_retention_days" {
  type    = number
  default = 7
}

variable "tags" {
  type    = map(string)
  default = {}
}
