variable "bucket_name" {
  description = "Globally unique name of the web app bucket."
  type        = string
}

variable "force_destroy" {
  description = "Allow terraform destroy to delete the bucket with its files."
  type        = bool
  default     = true
}

variable "tags" {
  type    = map(string)
  default = {}
}
