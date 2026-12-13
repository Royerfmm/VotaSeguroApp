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

  # 8 instances: the bastion, one ECS host per microservice and a second one for voter-registry and
  # voting-district, which take most of the load test (the lab allows 9). RabbitMQ, n8n, Mailpit and Grafana
  # run on Fargate. The hosts run in unlimited CPU credit mode: new t3 hosts start without credits, and in
  # standard mode they would run the load test at 20 % CPU.
  sizing = {
    bastion_instance_type      = "t3.micro"
    service_instance_type      = "t3.small"
    service_instance_counts    = { voter-registry = 2, voting-district = 2 }
    service_cpu_credits        = "unlimited"
    service_memory_reservation = 640
    service_memory             = 1024
    container_insights         = false
  }

  # The load test sends about 1,667 requests per second: one trace in ten keeps Grafana from slowing it down.
  tracing_sampling_probability = "0.1"

  # Room for the load test of every deployment (100,000 requests in one minute).
  throttling = {
    rate_limit  = 2500
    burst_limit = 3000
  }

  # Account of the automated tests (functional, E2E and load) that run after each deployment.
  qa_automation_account = true

  # QA is rebuilt often: deleted secrets go away at once.
  secret_recovery_days = 0
  log_retention_days   = 7
}
