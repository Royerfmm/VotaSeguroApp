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

# AWS Academy does not allow creating IAM roles: the Lambda authorizer runs with LabRole.
data "aws_iam_role" "lab" {
  name = var.lab_role_name
}

locals {
  name_prefix = "votaseguro-${var.environment}"
  ami_id      = nonsensitive(data.aws_ssm_parameter.al2023.value)
  account_id  = data.aws_caller_identity.current.account_id

  # n8n init scripts and workflows uploaded to the configuration bucket (key => file in the repository).
  infra_dir = "${path.root}/../../.."
  config_files = merge(
    { for f in fileset("${local.infra_dir}/n8n/init", "*") : "data/n8n/init/${f}" => "${local.infra_dir}/n8n/init/${f}" },
    { for f in fileset("${local.infra_dir}/n8n/workflows", "*.json") : "data/n8n/workflows/${f}" => "${local.infra_dir}/n8n/workflows/${f}" },
  )

  image_tag_parameter = "/${local.name_prefix}/pipeline/image-tag"

  # Port of every microservice (the same as in local development). The api-gateway microservice only runs
  # locally: in AWS, API Gateway, its Lambda authorizer and the load balancer do its work.
  service_ports = {
    auth            = 8081
    voter-registry  = 8082
    voting-district = 8083
    election        = 8084
    candidate       = 8085
  }

  # Public API paths of each microservice (the same routes as the api-gateway microservice).
  public_paths = {
    auth           = ["/v1/auth/*"]
    voter-registry = ["/v1/voters", "/v1/voters/*", "/v1/polling-places", "/v1/polling-places/*"]
    voting-district = [
      "/v1/provinces", "/v1/provinces/*", "/v1/cantons/*", "/v1/parishes/*", "/v1/faculties", "/v1/faculties/*",
      "/v1/buildings/*",
    ]
    election  = ["/v1/elections", "/v1/elections/*"]
    candidate = ["/v1/candidate-lists", "/v1/candidate-lists/*", "/v1/candidates/*", "/v1/ballots/*"]
  }

  # Header where API Gateway puts the caller's address (login rate limit of auth).
  client_ip_header = "X-Client-Ip"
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

  create_qa_automation_account = var.qa_automation_account
}

module "rds" {
  source = "../rds"

  name_prefix = local.name_prefix
  vpc_id      = module.network.vpc_id
  subnet_ids  = module.network.data_subnet_ids
  client_security_group_ids = {
    tasks   = module.ecs.task_security_group_id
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

  name_prefix  = local.name_prefix
  vpc_id       = module.network.vpc_id
  subnet_ids   = module.network.app_subnet_ids
  services     = { for name in var.services : name => local.service_ports[name] }
  public_paths = { for name in var.services : name => local.public_paths[name] if contains(keys(local.public_paths), name) }
}

module "support" {
  source = "../support-services"

  name_prefix        = local.name_prefix
  vpc_id             = module.network.vpc_id
  subnet_ids         = module.network.app_subnet_ids
  cluster_arn        = module.ecs.cluster_arn
  secret_arns        = module.secrets.secret_arns
  config_bucket      = module.config.bucket_name
  log_retention_days = var.log_retention_days

  # The n8n files must be in the bucket before n8n starts, and the NAT Gateway must exist to pull the images.
  depends_on = [module.network, module.config]
}


# ---------------------------------------------------------------------------------------------------------
# Microservices on Amazon ECS (EC2 hosts, one Auto Scaling Group per microservice).
# ---------------------------------------------------------------------------------------------------------
data "aws_ssm_parameter" "image_tag" {
  name = aws_ssm_parameter.image_tag.name
}

locals {
  secret_arns = module.secrets.secret_arns
  service_url = { for name, port in local.service_ports : name => "http://${module.load_balancer.dns_name}:${port}" }

  # Variables every microservice gets.
  common_environment = {
    JAVA_TOOL_OPTIONS            = "-XX:MaxRAMPercentage=75"
    OTEL_EXPORTER_OTLP_ENDPOINT  = "http://${module.support.host}:4318"
    TRACING_SAMPLING_PROBABILITY = var.tracing_sampling_probability
  }
  common_secrets = {
    AUTH_JWT_SECRET = local.secret_arns["jwt"]
  }

  # Database connection of the services that own one: AUTH_DB_HOST, AUTH_DB_PORT, ... and the password secret.
  database_environment = {
    for name, db in var.databases : name => {
      "${upper(replace(name, "-", "_"))}_DB_HOST" = module.rds.endpoints[name].host
      "${upper(replace(name, "-", "_"))}_DB_PORT" = tostring(module.rds.endpoints[name].port)
      "${upper(replace(name, "-", "_"))}_DB_NAME" = db.database
      "${upper(replace(name, "-", "_"))}_DB_USER" = db.username
    }
  }
  database_secrets = {
    for name, db in var.databases : name => {
      "${upper(replace(name, "-", "_"))}_DB_PASSWORD" = "${local.secret_arns["${name}-database"]}:password::"
    }
  }

  # What each microservice needs besides the common values and its database.
  service_environment = {
    auth = merge({
      RABBITMQ_HOST         = module.support.host
      AUTH_CLIENT_IP_HEADER = local.client_ip_header
      # Login attempts per caller address and minute (the api-gateway microservice did this before).
      AUTH_LOGIN_ATTEMPTS_PER_MINUTE = "10"
      # First administrator of the environment; created only when it does not exist yet.
      VOTASEGURO_SEED_ENABLED          = "true"
      VOTASEGURO_SEED_USERS_0_USERNAME = "admin"
      VOTASEGURO_SEED_USERS_0_ROLES_0  = "ADMINISTRATOR"
      VOTASEGURO_SEED_USERS_0_FULLNAME = "Administrador"
      },
      # Account of the automated tests (only QA).
      { for key, value in {
        VOTASEGURO_SEED_USERS_1_USERNAME = "qa-automation"
        VOTASEGURO_SEED_USERS_1_ROLES_0  = "ADMINISTRATOR"
        VOTASEGURO_SEED_USERS_1_FULLNAME = "Pruebas automatizadas"
      } : key => value if var.qa_automation_account }
    )
    voter-registry = {
      AUTH_SERVICE_URL            = local.service_url["auth"]
      VOTING_DISTRICT_SERVICE_URL = local.service_url["voting-district"]
    }
    election = {
      VOTING_DISTRICT_SERVICE_URL = local.service_url["voting-district"]
    }
    candidate = {
      ELECTION_SERVICE_URL       = local.service_url["election"]
      VOTER_REGISTRY_SERVICE_URL = local.service_url["voter-registry"]
    }
  }
  service_secrets = {
    auth = merge({
      RABBITMQ_USER                    = "${local.secret_arns["rabbitmq"]}:username::"
      RABBITMQ_PASSWORD                = "${local.secret_arns["rabbitmq"]}:password::"
      VOTASEGURO_SEED_USERS_0_PASSWORD = local.secret_arns["admin"]
      },
      { for key, value in {
        VOTASEGURO_SEED_USERS_1_PASSWORD = lookup(local.secret_arns, "qa-automation", "")
      } : key => value if var.qa_automation_account }
    )
  }
}

module "ecs" {
  source = "../ecs-cluster"

  name_prefix               = local.name_prefix
  vpc_id                    = module.network.vpc_id
  subnet_ids                = module.network.app_subnet_ids
  key_name                  = var.key_name
  instance_profile_name     = data.aws_iam_instance_profile.lab.name
  bastion_security_group_id = module.bastion.security_group_id
  alb_security_group_id     = module.load_balancer.security_group_id
  target_group_arns         = module.load_balancer.target_group_arns
  listener_ids              = module.load_balancer.listener_ids
  image_registry            = module.ecr.registry
  image_tag                 = data.aws_ssm_parameter.image_tag.insecure_value
  container_insights        = var.sizing.container_insights
  cpu_credits               = var.sizing.service_cpu_credits
  log_retention_days        = var.log_retention_days

  services = {
    for name in var.services : name => {
      port               = local.service_ports[name]
      instance_type      = var.sizing.service_instance_type
      instance_count     = lookup(var.sizing.service_instance_counts, name, 1)
      memory_reservation = var.sizing.service_memory_reservation
      memory             = var.sizing.service_memory
      environment = merge(
        local.common_environment,
        lookup(local.database_environment, name, {}),
        lookup(local.service_environment, name, {}),
      )
      secrets = merge(
        local.common_secrets,
        lookup(local.database_secrets, name, {}),
        lookup(local.service_secrets, name, {}),
      )
    }
  }

  # The NAT Gateway must exist before the hosts boot (they pull the images through it).
  depends_on = [module.network]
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

  lambda_role_arn       = data.aws_iam_role.lab.arn
  authorizer_source_dir = "${local.infra_dir}/lambda/session-authorizer"
  jwt_secret_arn        = local.secret_arns["jwt"]
  session_check_url     = "${local.service_url["auth"]}/v1/auth/sessions/current"
  auth_port             = local.service_ports["auth"]
  client_ip_header      = local.client_ip_header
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
    "ecs-cluster"  = module.ecs.cluster_name
    "ecs-services" = join(",", var.services)
    "support-host" = module.support.host
    "ecs-asgs"     = join(",", values(module.ecs.asg_names))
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
