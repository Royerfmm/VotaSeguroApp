# QA environment (its own AWS Academy lab). Small and cheap: one application host that can grow to two.
module "platform" {
  source = "../../modules/platform"

  environment        = "qa"
  vpc_cidr           = "10.10.0.0/16"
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

  # 4 instances at the start (NAT, bastion, data host, 1 application host), 5 at most: the lab allows 9.
  sizing = {
    nat_instance_type     = "t3.micro"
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

  # Account of the automated tests (functional, E2E and load) that run after each deployment.
  qa_automation_account = true

  # QA is rebuilt often: deleted secrets go away at once.
  secret_recovery_days = 0
  log_retention_days   = 7
}
