# Everything one environment needs, built from the same code for QA and PROD. Only the inputs change
# (sizes, counts, limits), so both environments stay alike.

data "aws_caller_identity" "current" {}

# Latest Amazon Linux 2023 image (AWS Academy only allows Amazon Linux and Windows AMIs).
data "aws_ssm_parameter" "al2023" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

data "aws_iam_instance_profile" "lab" {
  name = var.instance_profile_name
}

locals {
  name_prefix = "votaseguro-${var.environment}"
  ami_id      = nonsensitive(data.aws_ssm_parameter.al2023.value)
  account_id  = data.aws_caller_identity.current.account_id
}

module "network" {
  source = "../network"

  name_prefix        = local.name_prefix
  vpc_cidr           = var.vpc_cidr
  availability_zones = var.availability_zones
  nat_mode           = var.nat_mode
  nat_instance_type  = var.sizing.nat_instance_type
  ami_id             = local.ami_id
}

module "bastion" {
  source = "../bastion"

  name_prefix           = local.name_prefix
  vpc_id                = module.network.vpc_id
  subnet_id             = module.network.public_subnet_ids[0]
  ami_id                = local.ami_id
  instance_type         = var.sizing.bastion_instance_type
  key_name              = var.key_name
  admin_cidrs           = var.admin_cidrs
  instance_profile_name = data.aws_iam_instance_profile.lab.name
}

module "load_balancer" {
  source = "../load-balancer"

  name_prefix = local.name_prefix
  vpc_id      = module.network.vpc_id
  subnet_ids  = module.network.app_subnet_ids
  target_port = 30080
}

module "k3s" {
  source = "../k3s-cluster"

  name_prefix               = local.name_prefix
  vpc_id                    = module.network.vpc_id
  app_subnet_ids            = module.network.app_subnet_ids
  data_subnet_id            = module.network.data_subnet_ids[0]
  ami_id                    = local.ami_id
  key_name                  = var.key_name
  instance_profile_name     = data.aws_iam_instance_profile.lab.name
  bastion_security_group_id = module.bastion.security_group_id
  k3s_version               = var.k3s_version
  ingress_node_port         = 30080
  target_group_arns         = [module.load_balancer.target_group_arn]
  secret_recovery_days      = var.secret_recovery_days

  server_instance_type    = var.sizing.server_instance_type
  data_instance_type      = var.sizing.data_instance_type
  data_volume_size        = var.sizing.data_volume_size
  worker_instance_type    = var.sizing.worker_instance_type
  worker_min_size         = var.sizing.worker_min_size
  worker_desired_capacity = var.sizing.worker_desired_capacity
  worker_max_size         = var.sizing.worker_max_size

  # The NAT must exist before the nodes boot: they download k3s from the internet.
  depends_on = [module.network]
}

# The load balancer reaches the API gateway NodePort on the workers.
resource "aws_vpc_security_group_ingress_rule" "nodes_from_alb" {
  security_group_id            = module.k3s.nodes_security_group_id
  description                  = "API gateway NodePort from the internal ALB"
  ip_protocol                  = "tcp"
  from_port                    = 30080
  to_port                      = 30080
  referenced_security_group_id = module.load_balancer.security_group_id

  tags = { Component = "k3s" }
}

module "web" {
  source = "../web-hosting"

  bucket_name = "${local.name_prefix}-web-${local.account_id}"
}

module "api_gateway" {
  source = "../api-gateway"

  name_prefix            = local.name_prefix
  vpc_id                 = module.network.vpc_id
  subnet_ids             = module.network.app_subnet_ids
  alb_listener_arn       = module.load_balancer.listener_arn
  alb_security_group_id  = module.load_balancer.security_group_id
  cors_allowed_origins   = [module.web.website_url]
  throttling_rate_limit  = var.throttling.rate_limit
  throttling_burst_limit = var.throttling.burst_limit
  log_retention_days     = var.log_retention_days
}

module "ecr" {
  source = "../ecr"

  name_prefix  = "votaseguro"
  services     = var.services
  force_delete = var.environment == "qa"
}

module "secrets" {
  source = "../secrets"

  name_prefix          = local.name_prefix
  databases            = var.databases
  recovery_window_days = var.secret_recovery_days
}

# ---------------------------------------------------------------------------------------------------------
# Values the GitHub Actions pipeline reads with `aws ssm get-parameter` (no need to read the Terraform state).
# ---------------------------------------------------------------------------------------------------------
locals {
  pipeline_parameters = {
    "api-url"             = module.api_gateway.api_url
    "web-url"             = module.web.website_url
    "web-bucket"          = module.web.bucket_name
    "ecr-registry"        = module.ecr.registry
    "k3s-server-instance" = module.k3s.server_instance_id
    "worker-asg"          = module.k3s.worker_asg_name
  }
}

resource "aws_ssm_parameter" "pipeline" {
  for_each = local.pipeline_parameters

  name  = "/${local.name_prefix}/pipeline/${each.key}"
  type  = "String"
  value = each.value

  tags = { Component = "pipeline" }
}
