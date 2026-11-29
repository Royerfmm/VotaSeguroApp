variable "name_prefix" {
  type = string
}

variable "databases" {
  description = "Database of each microservice: engine (postgres or mysql), database name and user."
  type = map(object({
    engine   = string
    database = string
    username = string
  }))
}

variable "recovery_window_days" {
  description = "Days a deleted secret can still be restored (0 deletes it at once, handy to rebuild QA)."
  type        = number
  default     = 0
}

variable "tags" {
  type    = map(string)
  default = {}
}
