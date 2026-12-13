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
  description = "Listener of the internal load balancer that routes the public paths."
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

variable "lambda_role_arn" {
  description = "Execution role of the Lambda authorizer."
  type        = string
}

variable "authorizer_source_dir" {
  description = "Folder with the code of the Lambda authorizer."
  type        = string
}

variable "jwt_secret_arn" {
  description = "Secret with the key that signs the tokens."
  type        = string
}

variable "session_check_url" {
  description = "Endpoint of the auth service that tells whether a session is active."
  type        = string
}

variable "auth_port" {
  description = "Port of the auth service on the internal load balancer."
  type        = number
}

variable "authorizer_cache_seconds" {
  description = "Seconds an authorizer answer is reused for the same token."
  type        = number
  default     = 10
}

variable "client_ip_header" {
  description = "Header that carries the caller's address to the microservices."
  type        = string
  default     = "X-Client-Ip"
}
