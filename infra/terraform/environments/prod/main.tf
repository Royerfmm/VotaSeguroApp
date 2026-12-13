# Production environment (its own AWS Academy lab). One or two ECS hosts per microservice.
module "platform" {
  source = "../../modules/platform"

  environment        = "prod"
  vpc_cidr           = "10.20.0.0/16"
  availability_zones = ["${var.region}a", "${var.region}b"]

  key_name              = var.key_name
  instance_profile_name = var.instance_profile_name
  admin_cidrs           = var.admin_cidrs

  services = ["api-gateway", "auth", "voter-registry", "voting-district"]

  # One database per microservice.
  databases = {
    auth            = { engine = "postgres", database = "auth_db", username = "auth_user" }
    voter-registry  = { engine = "postgres", database = "voter_registry_db", username = "voter_registry_user" }
    voting-district = { engine = "mysql", database = "voting_district_db", username = "voting_district_user" }
  }

  # One Amazon RDS instance per microservice: a week of backups, protected against deletion, and a final
  # snapshot if one is ever deleted (AWS Academy does not allow Multi-AZ).
  database = {
    instance_class        = "db.t3.small"
    allocated_storage     = 30
    backup_retention_days = 7
    deletion_protection   = true
    final_snapshot        = true
  }

  # 9 instances, the lab limit: bastion, data host and one ECS host per microservice, with a second host
  # for the busiest ones (api-gateway, auth and voter-registry).
  sizing = {
    bastion_instance_type      = "t3.micro"
    data_instance_type         = "t3.large"
    data_volume_size           = 30
    service_instance_type      = "t3.medium"
    service_instance_counts    = { api-gateway = 2, auth = 2, voter-registry = 2 }
    service_memory_reservation = 1024
    service_memory             = 1536
    container_insights         = true
  }

  tracing_sampling_probability = "0.1"

  throttling = {
    rate_limit  = 200
    burst_limit = 400
  }

  # A deleted secret can be restored for 7 days.
  secret_recovery_days = 7
  log_retention_days   = 30
}
