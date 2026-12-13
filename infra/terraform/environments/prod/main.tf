# Production environment (its own AWS Academy lab). One or two ECS hosts per microservice.
module "platform" {
  source = "../../modules/platform"

  environment        = "prod"
  vpc_cidr           = "10.20.0.0/16"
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

  # One Amazon RDS instance per microservice: a week of backups, protected against deletion, and a final
  # snapshot if one is ever deleted (AWS Academy does not allow Multi-AZ).
  database = {
    instance_class        = "db.t3.small"
    allocated_storage     = 30
    backup_retention_days = 7
    deletion_protection   = true
    final_snapshot        = true
  }

  # 9 instances, the lab limit: the bastion, two ECS hosts for auth, voter-registry and voting-district (the
  # busiest on election day) and one for election and candidate. RabbitMQ, n8n, Mailpit and Grafana run on
  # Fargate.
  sizing = {
    bastion_instance_type      = "t3.micro"
    service_instance_type      = "t3.medium"
    service_instance_counts    = { auth = 2, voter-registry = 2, voting-district = 2, election = 1, candidate = 1 }
    service_cpu_credits        = "standard"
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
