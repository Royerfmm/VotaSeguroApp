variable "name_prefix" {
  description = "Prefix of every resource name, for example votaseguro-qa."
  type        = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private application subnets (two availability zones)."
  type        = list(string)
}

variable "ami_id" {
  description = "Amazon Linux 2023 AMI."
  type        = string
}

variable "instance_type" {
  type    = string
  default = "t3.medium"
}

variable "min_size" {
  type = number
}

variable "desired_capacity" {
  type = number
}

variable "max_size" {
  type = number
}

variable "health_check_type" {
  description = "EC2: a host is replaced only when the instance fails. ELB: it is also replaced when the load balancer sees the API gateway unhealthy (the microservices stopped answering)."
  type        = string
  default     = "EC2"

  validation {
    condition     = contains(["EC2", "ELB"], var.health_check_type)
    error_message = "health_check_type must be EC2 or ELB."
  }
}

variable "health_check_grace_period" {
  description = "Seconds a new host has to start Docker and the microservices before its health counts."
  type        = number
  default     = 300
}

variable "cpu_target" {
  description = "Average CPU (percent) the Auto Scaling Group keeps by adding or removing hosts."
  type        = number
  default     = 60
}

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile (LabInstanceProfile): reads secrets, parameters, the configuration bucket and ECR."
  type        = string
}

variable "alb_security_group_id" {
  description = "Security group of the internal load balancer, allowed to reach the API gateway port."
  type        = string
}

variable "bastion_security_group_id" {
  type = string
}

variable "target_group_arns" {
  description = "Load balancer target groups the hosts register in."
  type        = list(string)
}

variable "gateway_port" {
  description = "Port of the api-gateway container on the host."
  type        = number
  default     = 8080
}

variable "config_bucket" {
  description = "Bucket that holds app/compose.yml."
  type        = string
}

variable "config_version" {
  description = "Changes when a configuration file changes; the new launch template version makes the pipeline replace the hosts one by one."
  type        = string
}

variable "compose_version" {
  description = "Docker Compose plugin version installed on the hosts."
  type        = string
}

variable "data_host_ip" {
  description = "Private IP of the data host (databases, broker, collector)."
  type        = string
}

variable "ecr_registry" {
  description = "ECR registry host of this account."
  type        = string
}

variable "web_url" {
  description = "Public URL of the web app (allowed CORS origin)."
  type        = string
}

variable "image_tag_parameter" {
  description = "SSM parameter with the image tag to run (written by the pipeline)."
  type        = string
}

variable "tracing_sampling_probability" {
  description = "Share of requests traced."
  type        = string
  default     = "1.0"
}

variable "tags" {
  type    = map(string)
  default = {}
}
