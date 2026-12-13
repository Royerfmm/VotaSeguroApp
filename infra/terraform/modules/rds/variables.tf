variable "name_prefix" {
  type = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_ids" {
  description = "Private subnets of the databases (two availability zones)."
  type        = list(string)
}

variable "client_security_group_ids" {
  description = "Security groups allowed to connect, by name (for example app and bastion)."
  type        = map(string)
}

variable "databases" {
  description = "Database of each microservice: engine (postgres or mysql), database name and user."
  type = map(object({
    engine   = string
    database = string
    username = string
  }))

  validation {
    condition     = alltrue([for db in var.databases : contains(["postgres", "mysql"], db.engine)])
    error_message = "The engine of every database must be postgres or mysql."
  }
}

variable "passwords" {
  description = "Password of each database user, by microservice."
  type        = map(string)
  sensitive   = true
}

variable "instance_class" {
  description = "RDS instance class (AWS Academy allows nano to medium)."
  type        = string
  default     = "db.t3.micro"
}

variable "allocated_storage" {
  description = "Storage of each database in GB (AWS Academy allows up to 100)."
  type        = number
  default     = 20
}

variable "postgres_version" {
  type    = string
  default = "17"
}

variable "mysql_version" {
  type    = string
  default = "8.4"
}

variable "backup_retention_days" {
  description = "Days of automated backups (0 turns them off)."
  type        = number
  default     = 1
}

variable "deletion_protection" {
  type    = bool
  default = false
}

variable "final_snapshot" {
  description = "Take a snapshot when a database is deleted."
  type        = bool
  default     = false
}

variable "tags" {
  type    = map(string)
  default = {}
}
