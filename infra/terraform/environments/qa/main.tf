# QA environment (its own AWS Academy lab). Small and cheap: one application host that can grow to two.
module "platform" {
  source = "../../modules/platform"

  environment        = "qa"
  vpc_cidr           = "10.10.0.0/16"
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

  # One Amazon RDS instance per microservice: small, single AZ, one day of backups.
  database = {
    instance_class        = "db.t3.micro"
    allocated_storage     = 20
    backup_retention_days = 1
    deletion_protection   = false
    final_snapshot        = false
  }

  # 3 instances at the start (bastion, data host, 1 application host), 4 at most: the lab allows 9.
  sizing = {
    bastion_instance_type = "t3.micro"
    data_instance_type    = "t3.medium"
    data_volume_size      = 20
    app_instance_type     = "t3.medium"
    app_min_size          = 1
    app_desired_capacity  = 1
    app_max_size          = 2
  }

  tracing_sampling_probability = "1.0"

  throttling = {
    rate_limit  = 50
    burst_limit = 100
  }

  # QA is rebuilt often: deleted secrets go away at once.
  secret_recovery_days = 0
  log_retention_days   = 7
}
