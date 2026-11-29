variable "name_prefix" {
  description = "Prefix of the repositories, for example votaseguro."
  type        = string
}

variable "services" {
  description = "Microservices that get a Docker image repository."
  type        = list(string)
}

variable "keep_images" {
  description = "Number of images kept per repository; older ones are deleted to save storage."
  type        = number
  default     = 15
}

variable "force_delete" {
  description = "Allow terraform destroy to delete repositories that still hold images."
  type        = bool
  default     = false
}

variable "tags" {
  type    = map(string)
  default = {}
}
