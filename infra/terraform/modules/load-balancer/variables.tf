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

variable "services" {
  description = "Port of each microservice, by name."
  type        = map(number)
}

variable "public_paths" {
  description = "Public API paths of each microservice (ALB path patterns, * matches any characters)."
  type        = map(list(string))
}

variable "health_check_path" {
  description = "Health path of the microservices (Spring Boot Actuator readiness probe)."
  type        = string
  default     = "/actuator/health/readiness"
}

variable "tags" {
  type    = map(string)
  default = {}
}
