# Production environment (its own AWS Academy lab). Two application hosts that can grow to four.
module "platform" {
  source = "../../modules/platform"

  environment        = "prod"
  vpc_cidr           = "10.20.0.0/16"
  availability_zones = ["${var.region}a", "${var.region}b"]
  nat_mode           = var.nat_mode

  key_name              = var.key_name
  instance_profile_name = var.instance_profile_name
  admin_cidrs           = var.admin_cidrs

  services = ["api-gateway", "auth", "voter-registry", "voting-district"]

  # One database per microservice, as containers on the data host.
  databases = {
    auth            = { engine = "postgres", database = "auth_db", username = "auth_user" }
    voter-registry  = { engine = "postgres", database = "voter_registry_db", username = "voter_registry_user" }
    voting-district = { engine = "mysql", database = "voting_district_db", username = "voting_district_user" }
  }

  # 5 instances at the start (NAT, bastion, data host, 2 application hosts), 7 at most: the lab allows 9.
  sizing = {
    nat_instance_type     = "t3.micro"
    bastion_instance_type = "t3.micro"
    data_instance_type    = "t3.large"
    data_volume_size      = 30
    app_instance_type     = "t3.large"
    app_min_size          = 2
    app_desired_capacity  = 2
    app_max_size          = 4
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
