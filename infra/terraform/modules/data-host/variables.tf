variable "name_prefix" {
  description = "Prefix of every resource name, for example votaseguro-qa."
  type        = string
}

variable "vpc_id" {
  type = string
}

variable "subnet_id" {
  description = "Private data subnet."
  type        = string
}

variable "ami_id" {
  description = "Amazon Linux 2023 AMI."
  type        = string
}

variable "instance_type" {
  type    = string
  default = "t3.medium"
}

variable "volume_size" {
  description = "Size in GB of the EBS volume that keeps the Docker volumes (AWS Academy allows up to 100 GB)."
  type        = number
  default     = 20
}

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile (LabInstanceProfile): reads the secrets and the configuration bucket."
  type        = string
}

variable "app_security_group_id" {
  description = "Security group of the application hosts, allowed to reach the databases and the broker."
  type        = string
}

variable "bastion_security_group_id" {
  description = "Security group of the bastion, allowed to reach SSH and the admin consoles."
  type        = string
}

variable "config_bucket" {
  description = "Bucket that holds data/compose.yml and the n8n files."
  type        = string
}

variable "compose_version" {
  description = "Docker Compose plugin version installed on the host."
  type        = string
}

variable "termination_protection" {
  description = "Protects the instance against termination (console, API and terraform destroy). Turn it off before a planned replacement."
  type        = bool
  default     = false
}

variable "backup_bucket" {
  description = "Bucket for the daily database dumps. Empty: no backups."
  type        = string
  default     = ""
}

variable "tags" {
  type    = map(string)
  default = {}
}
