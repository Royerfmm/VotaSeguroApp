variable "bucket_name" {
  description = "Globally unique name of the configuration bucket."
  type        = string
}

variable "files" {
  description = "Files to upload: object key => local path."
  type        = map(string)
}

variable "tags" {
  type    = map(string)
  default = {}
}
