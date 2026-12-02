# Production environment (its own AWS Academy lab). Same code as QA, but sized and protected for real use:
# five application hosts over two availability zones, replaced automatically when the load balancer sees them
# unhealthy, daily database backups, a protected data host and CloudWatch alarms.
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

  # 8 instances at the start (NAT, bastion, data host, 5 application hosts), 9 at most: the AWS Academy limit
  # (9 instances and 32 vCPU per lab). Outside AWS Academy, app_max_size can grow to 10.
  sizing = {
    nat_instance_type     = "t3.small"
    bastion_instance_type = "t3.micro"
    data_instance_type    = "t3.large"
    data_volume_size      = 50
    app_instance_type     = "t3.large"
    app_min_size          = 5
    app_desired_capacity  = 5
    app_max_size          = 6
    app_cpu_target        = 50

    # A host whose API gateway stops answering is replaced. 10 minutes to boot, and 2 minutes without answering
    # (8 checks) before it leaves the load balancer, so a restart during a deployment does not replace it.
    app_health_check_type         = "ELB"
    app_health_check_grace_period = 600
    app_unhealthy_threshold       = 8
  }

  safeguards = {
    data_host_termination_protection = true
    backup_retention_days            = 14
    alarms                           = true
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
