# QA environment (its own AWS Academy lab). Small and cheap: one ECS host per microservice.
module "platform" {
  source = "../../modules/platform"

  environment        = "qa"
  vpc_cidr           = "10.10.0.0/16"
  availability_zones = ["${var.region}a", "${var.region}b"]

  key_name              = var.key_name
  instance_profile_name = var.instance_profile_name
  admin_cidrs           = var.admin_cidrs

  services = ["auth", "voter-registry", "voting-district", "election", "candidate"]

  # One database per microservice.
  databases = {
    auth            = { engine = "postgres", database = "auth_db", username = "auth_user" }
    voter-registry  = { engine = "postgres", database = "voter_registry_db", username = "voter_registry_user" }
    voting-district = { engine = "mysql", database = "voting_district_db", username = "voting_district_user" }
    election        = { engine = "postgres", database = "election_db", username = "election_user" }
    candidate       = { engine = "mysql", database = "candidate_db", username = "candidate_user" }
  }

  # One Amazon RDS instance per microservice: small, single AZ, one day of backups.
  database = {
    instance_class        = "db.t3.micro"
    allocated_storage     = 20
    backup_retention_days = 1
    deletion_protection   = false
    final_snapshot        = false
  }

  # 6 instances: the bastion and one ECS host per microservice (the lab allows 9). RabbitMQ, n8n, Mailpit
  # and Grafana run on Fargate.
  sizing = {
    bastion_instance_type      = "t3.micro"
    service_instance_type      = "t3.small"
    service_instance_counts    = {}
    service_memory_reservation = 640
    service_memory             = 1024
    container_insights         = false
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
