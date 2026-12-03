# Data host: one EC2 instance in the private data subnet that runs, with Docker Compose, the databases of the
# microservices (PostgreSQL and MySQL), RabbitMQ, n8n, Mailpit and Grafana. Docker keeps its volumes on a
# separate EBS volume, so the data survives if the instance is replaced.

data "aws_region" "current" {}

data "aws_default_tags" "current" {}

data "aws_subnet" "data" {
  id = var.subnet_id
}

locals {
  tags     = merge(var.tags, { Component = "data-host" })
  all_tags = merge(data.aws_default_tags.current.tags, local.tags)
}

resource "aws_security_group" "data" {
  name        = "${var.name_prefix}-data-host-sg"
  description = "Data host: databases and broker for the application hosts, consoles for the bastion"
  vpc_id      = var.vpc_id

  egress {
    description = "Outbound traffic (through the NAT)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-data-host-sg" })
}

# Ports used by the microservices: PostgreSQL (auth 5433, voter-registry 5434), MySQL 3307, RabbitMQ 5672
# and the OpenTelemetry collector 4317-4318.
resource "aws_vpc_security_group_ingress_rule" "from_app" {
  for_each = {
    auth-db            = 5433
    voter-registry-db  = 5434
    voting-district-db = 3307
    rabbitmq           = 5672
    otlp-grpc          = 4317
    otlp-http          = 4318
  }

  security_group_id            = aws_security_group.data.id
  description                  = "${each.key} from the application hosts"
  ip_protocol                  = "tcp"
  from_port                    = each.value
  to_port                      = each.value
  referenced_security_group_id = var.app_security_group_id
}

# SSH and the admin consoles (RabbitMQ 15672, n8n 5678, Mailpit 8025, Grafana 3000), through an SSH tunnel.
resource "aws_vpc_security_group_ingress_rule" "from_bastion" {
  for_each = {
    ssh      = 22
    rabbitmq = 15672
    n8n      = 5678
    mailpit  = 8025
    grafana  = 3000
  }

  security_group_id            = aws_security_group.data.id
  description                  = "${each.key} from the bastion"
  ip_protocol                  = "tcp"
  from_port                    = each.value
  to_port                      = each.value
  referenced_security_group_id = var.bastion_security_group_id
}

resource "aws_ebs_volume" "data" {
  availability_zone = data.aws_subnet.data.availability_zone
  size              = var.volume_size
  type              = "gp3"
  encrypted         = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-data-volume", Role = "database-storage" })
}

resource "aws_instance" "data" {
  ami                    = var.ami_id
  instance_type          = var.instance_type
  subnet_id              = var.subnet_id
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.data.id]
  iam_instance_profile   = var.instance_profile_name

  # PROD: the instance cannot be terminated from the console, the API or Terraform until this is turned off.
  disable_api_termination = var.termination_protection

  # Moves the instance to healthy hardware if AWS detects a host failure (same id, IP and data volume).
  maintenance_options {
    auto_recovery = "default"
  }

  metadata_options {
    http_tokens = "required"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 20
    encrypted   = true
    tags        = merge(local.all_tags, { Name = "${var.name_prefix}-data-host-root" })
  }

  user_data = templatefile("${path.module}/templates/data-host.sh.tftpl", {
    region          = data.aws_region.current.region
    name_prefix     = var.name_prefix
    config_bucket   = var.config_bucket
    compose_version = var.compose_version
    data_volume_id  = aws_ebs_volume.data.id
    backup_bucket   = var.backup_bucket
  })

  # The first boot script only runs once: a change replaces the instance (the data stays on the EBS volume).
  # Changes of the Compose files are applied by the start script on the next boot.
  user_data_replace_on_change = true

  # The databases must not be replaced by an AMI update.
  lifecycle {
    ignore_changes = [ami]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-data-host", Role = "data-host" })
}

resource "aws_volume_attachment" "data" {
  device_name = "/dev/sdf"
  volume_id   = aws_ebs_volume.data.id
  instance_id = aws_instance.data.id
}
