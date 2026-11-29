variable "name_prefix" {
  description = "Prefix of every resource name."
  type        = string
}

variable "vpc_id" {
  type = string
}

variable "app_subnet_ids" {
  description = "Private application subnets (control plane and workers)."
  type        = list(string)
}

variable "data_subnet_id" {
  description = "Private data subnet of the database node."
  type        = string
}

variable "ami_id" {
  description = "Amazon Linux 2023 AMI of the nodes."
  type        = string
}

variable "key_name" {
  description = "EC2 key pair (vockey in AWS Academy)."
  type        = string
}

variable "instance_profile_name" {
  description = "Instance profile of the nodes (LabInstanceProfile in AWS Academy). It lets them read the k3s token and pull images from ECR."
  type        = string
}

variable "bastion_security_group_id" {
  description = "Security group of the bastion, allowed to reach the nodes by SSH and the Kubernetes API."
  type        = string
}

variable "k3s_channel" {
  description = "k3s release channel installed on the nodes."
  type        = string
  default     = "stable"
}

variable "k3s_version" {
  description = "Exact k3s version (for example v1.34.1+k3s1). Empty means the latest of k3s_channel."
  type        = string
  default     = ""
}

variable "server_instance_type" {
  type    = string
  default = "t3.medium"
}

variable "data_instance_type" {
  description = "Instance type of the node that runs the database containers."
  type        = string
  default     = "t3.medium"
}

variable "data_volume_size" {
  description = "Size in GB of the EBS volume that keeps the database files (AWS Academy allows up to 100 GB)."
  type        = number
  default     = 20
}

variable "worker_instance_type" {
  type    = string
  default = "t3.medium"
}

variable "worker_min_size" {
  type = number
}

variable "worker_desired_capacity" {
  type = number
}

variable "worker_max_size" {
  type = number
}

variable "worker_cpu_target" {
  description = "Average CPU (percent) the Auto Scaling Group keeps on the workers by adding or removing nodes."
  type        = number
  default     = 60
}

variable "ingress_node_port" {
  description = "NodePort of the API gateway service; the load balancer sends traffic to it."
  type        = number
  default     = 30080
}

variable "target_group_arns" {
  description = "Load balancer target groups the workers register in."
  type        = list(string)
  default     = []
}

variable "secret_recovery_days" {
  description = "Days a deleted secret can still be restored (0 deletes it at once)."
  type        = number
  default     = 0
}

variable "tags" {
  type    = map(string)
  default = {}
}
