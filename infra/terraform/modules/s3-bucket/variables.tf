variable "name" {
  description = "Globally unique bucket name."
  type        = string
}

variable "force_destroy" {
  description = "Delete the bucket and its files when it is removed from Terraform (terraform destroy)."
  type        = bool
  default     = false
}

variable "tags" {
  description = "Tags added to the provider default tags."
  type        = map(string)
  default     = {}
}
