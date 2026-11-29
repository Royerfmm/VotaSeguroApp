variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private app subnets where the internal load balancer lives (two availability zones)."
  type        = list(string)
}

variable "target_port" {
  description = "NodePort of the API gateway service on the workers."
  type        = number
}

variable "health_check_path" {
  description = "Health path of the API gateway (Spring Boot Actuator readiness probe)."
  type        = string
  default     = "/actuator/health/readiness"
}

variable "tags" {
  type    = map(string)
  default = {}
}
