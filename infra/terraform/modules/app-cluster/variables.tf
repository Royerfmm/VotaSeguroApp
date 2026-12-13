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
  description = "Private IP of the data host (broker, collector)."
  type        = string
}

variable "database_endpoints" {
  description = "Host and port of the RDS database of each microservice."
  type        = map(object({ host = string, port = number }))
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
