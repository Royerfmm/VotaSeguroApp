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

  # Compose files and n8n workflows uploaded to the configuration bucket (key => file in the repository).
  infra_dir = "${path.root}/../../.."
  config_files = merge(
    { "app/compose.yml" = "${local.infra_dir}/compose/app/compose.yml" },
    { "data/compose.yml" = "${local.infra_dir}/compose/data/compose.yml" },
    { for f in fileset("${local.infra_dir}/n8n/init", "*") : "data/n8n/init/${f}" => "${local.infra_dir}/n8n/init/${f}" },
    { for f in fileset("${local.infra_dir}/n8n/workflows", "*.json") : "data/n8n/workflows/${f}" => "${local.infra_dir}/n8n/workflows/${f}" },
  )

  image_tag_parameter = "/${local.name_prefix}/pipeline/image-tag"
}

module "network" {
  source = "../network"

  name_prefix        = local.name_prefix
  vpc_cidr           = var.vpc_cidr
  availability_zones = var.availability_zones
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

module "config" {
  source = "../config-bucket"

  bucket_name = "${local.name_prefix}-config-${local.account_id}"
  files       = local.config_files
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

module "rds" {
  source = "../rds"

  name_prefix = local.name_prefix
  vpc_id      = module.network.vpc_id
  subnet_ids  = module.network.data_subnet_ids
  client_security_group_ids = {
    app     = module.app.security_group_id
    bastion = module.bastion.security_group_id
  }
  databases             = var.databases
  passwords             = module.secrets.database_passwords
  instance_class        = var.database.instance_class
  allocated_storage     = var.database.allocated_storage
  backup_retention_days = var.database.backup_retention_days
  deletion_protection   = var.database.deletion_protection
  final_snapshot        = var.database.final_snapshot
}

module "web" {
  source = "../web-hosting"

  bucket_name = "${local.name_prefix}-web-${local.account_id}"
}

module "load_balancer" {
  source = "../load-balancer"

  name_prefix = local.name_prefix
  vpc_id      = module.network.vpc_id
  subnet_ids  = module.network.app_subnet_ids
  target_port = 8080
}

module "data_host" {
  source = "../data-host"

  name_prefix               = local.name_prefix
  vpc_id                    = module.network.vpc_id
  subnet_id                 = module.network.data_subnet_ids[0]
  ami_id                    = local.ami_id
  instance_type             = var.sizing.data_instance_type
  volume_size               = var.sizing.data_volume_size
  key_name                  = var.key_name
  instance_profile_name     = data.aws_iam_instance_profile.lab.name
  app_security_group_id     = module.app.security_group_id
  bastion_security_group_id = module.bastion.security_group_id
  config_bucket             = module.config.bucket_name
  compose_version           = var.compose_version

  # The NAT, the secrets and the Compose files must exist before the host boots.
  depends_on = [module.network, module.secrets, module.config]
}

module "app" {
  source = "../app-cluster"

  name_prefix               = local.name_prefix
  vpc_id                    = module.network.vpc_id
  subnet_ids                = module.network.app_subnet_ids
  ami_id                    = local.ami_id
  instance_type             = var.sizing.app_instance_type
  min_size                  = var.sizing.app_min_size
  desired_capacity          = var.sizing.app_desired_capacity
  max_size                  = var.sizing.app_max_size
  key_name                  = var.key_name
  instance_profile_name     = data.aws_iam_instance_profile.lab.name
  alb_security_group_id     = module.load_balancer.security_group_id
  bastion_security_group_id = module.bastion.security_group_id
  target_group_arns         = [module.load_balancer.target_group_arn]
  config_bucket             = module.config.bucket_name
  config_version            = module.config.files_version
  compose_version           = var.compose_version
  data_host_ip              = module.data_host.private_ip
  database_endpoints        = module.rds.endpoints
  ecr_registry              = module.ecr.registry
  web_url                   = module.web.website_url
  image_tag_parameter       = local.image_tag_parameter

  tracing_sampling_probability = var.tracing_sampling_probability

  depends_on = [module.network, module.secrets]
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

# ---------------------------------------------------------------------------------------------------------
# Values the GitHub Actions pipeline reads with `aws ssm get-parameter` (no need to read the Terraform state).
# ---------------------------------------------------------------------------------------------------------
locals {
  pipeline_parameters = {
    "api-url"      = module.api_gateway.api_url
    "web-url"      = module.web.website_url
    "web-bucket"   = module.web.bucket_name
    "ecr-registry" = module.ecr.registry
    "app-asg"      = module.app.asg_name
  }
}

resource "aws_ssm_parameter" "pipeline" {
  for_each = local.pipeline_parameters

  name  = "/${local.name_prefix}/pipeline/${each.key}"
  type  = "String"
  value = each.value

  tags = { Component = "pipeline" }
}

# Image tag the application hosts run. The pipeline writes it on every deployment, so Terraform only creates it.
resource "aws_ssm_parameter" "image_tag" {
  name  = local.image_tag_parameter
  type  = "String"
  value = "none"

  lifecycle {
    ignore_changes = [value]
  }

  tags = { Component = "pipeline" }
}
