variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private subnets of the VPC Link."
  type        = list(string)
}

variable "alb_listener_arn" {
  description = "Listener of the internal load balancer."
  type        = string
}

variable "alb_security_group_id" {
  type = string
}

variable "cors_allowed_origins" {
  description = "Browser origins allowed to call the API (the web app)."
  type        = list(string)
}

variable "throttling_rate_limit" {
  description = "Steady requests per second allowed for the whole API."
  type        = number
}

variable "throttling_burst_limit" {
  description = "Requests allowed in a burst."
  type        = number
}

variable "log_retention_days" {
  type    = number
  default = 7
}

variable "tags" {
  type    = map(string)
  default = {}
}
