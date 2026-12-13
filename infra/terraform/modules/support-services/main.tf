# Shared platform tools as ECS tasks on AWS Fargate (no EC2 instance of their own): RabbitMQ (Amazon MQ is not
# available in AWS Academy), n8n (welcome e-mails), Mailpit (e-mail sandbox) and Grafana LGTM (the OpenTelemetry
# collector plus Grafana, Loki, Tempo and Prometheus). An internal Network Load Balancer gives each of them a
# fixed address: the microservices use it for AMQP and OTLP, and the admin consoles are reached through an SSH
# tunnel from the bastion.
#
# Their data lives in the task (ephemeral): RabbitMQ queues and Grafana history start empty after a restart,
# and n8n imports its credentials and workflows on every start (infra/n8n). The business data is in RDS.

data "aws_region" "current" {}

data "aws_iam_role" "lab" {
  name = var.lab_role_name
}

data "aws_vpc" "this" {
  id = var.vpc_id
}

locals {
  tags = merge(var.tags, { Component = "support-services" })

  # Ports published on the load balancer, by tool.
  ports = {
    rabbitmq      = { rabbitmq-amqp = 5672, rabbitmq-console = 15672 }
    n8n           = { n8n = 5678 }
    mailpit       = { mailpit-smtp = 1025, mailpit-console = 8025 }
    observability = { otlp-grpc = 4317, otlp-http = 4318, grafana = 3000 }
  }
  listeners = merge([for service, ports in local.ports : {
    for name, port in ports : name => { service = service, port = port }
  }]...)

  nlb_host = aws_lb.support.dns_name

  log_options = {
    for service in keys(local.ports) : service => {
      awslogs-group         = aws_cloudwatch_log_group.support[service].name
      awslogs-region        = data.aws_region.current.region
      awslogs-stream-prefix = service
    }
  }
}

# ---------------------------------------------------------------------------------------------------------
# Network Load Balancer (TCP) in front of the tools.
# ---------------------------------------------------------------------------------------------------------
resource "aws_security_group" "nlb" {
  name        = "${var.name_prefix}-support-nlb-sg"
  description = "Support NLB: broker, collector, SMTP and consoles from inside the VPC"
  vpc_id      = var.vpc_id

  ingress {
    description = "Support ports from the VPC (microservices, n8n, bastion tunnels)"
    from_port   = 0
    to_port     = 65535
    protocol    = "tcp"
    cidr_blocks = [data.aws_vpc.this.cidr_block]
  }

  egress {
    description = "To the support tasks"
    from_port   = 0
    to_port     = 65535
    protocol    = "tcp"
    cidr_blocks = [data.aws_vpc.this.cidr_block]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-support-nlb-sg" })
}

resource "aws_lb" "support" {
  name               = "${var.name_prefix}-support"
  internal           = true
  load_balancer_type = "network"
  security_groups    = [aws_security_group.nlb.id]
  subnets            = var.subnet_ids

  enable_cross_zone_load_balancing = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-support" })
}

resource "aws_lb_target_group" "support" {
  for_each = local.listeners

  name                 = substr("${var.name_prefix}-${each.key}", 0, 32)
  port                 = each.value.port
  protocol             = "TCP"
  vpc_id               = var.vpc_id
  target_type          = "ip"
  deregistration_delay = 15

  health_check {
    protocol            = "TCP"
    interval            = 15
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-${each.key}-tg", Service = each.value.service })
}

resource "aws_lb_listener" "support" {
  for_each = local.listeners

  load_balancer_arn = aws_lb.support.arn
  port              = each.value.port
  protocol          = "TCP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.support[each.key].arn
  }

  tags = merge(local.tags, { Service = each.value.service })
}

resource "aws_security_group" "tasks" {
  name        = "${var.name_prefix}-support-tasks-sg"
  description = "Support tasks: their ports from the support NLB, outbound to the internet (SMTP, images)"
  vpc_id      = var.vpc_id

  ingress {
    description     = "Support ports from the NLB"
    from_port       = 0
    to_port         = 65535
    protocol        = "tcp"
    security_groups = [aws_security_group.nlb.id]
  }

  egress {
    description = "Outbound traffic (through the NAT Gateway)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-support-tasks-sg" })
}

resource "aws_cloudwatch_log_group" "support" {
  for_each = local.ports

  name              = "/ecs/${var.name_prefix}/${each.key}"
  retention_in_days = var.log_retention_days

  tags = merge(local.tags, { Service = each.key })
}

# ---------------------------------------------------------------------------------------------------------
# Task definitions.
# ---------------------------------------------------------------------------------------------------------
resource "aws_ecs_task_definition" "rabbitmq" {
  family                   = "${var.name_prefix}-rabbitmq"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = data.aws_iam_role.lab.arn
  task_role_arn            = data.aws_iam_role.lab.arn

  container_definitions = jsonencode([{
    name         = "rabbitmq"
    image        = var.images.rabbitmq
    essential    = true
    portMappings = [for port in values(local.ports.rabbitmq) : { containerPort = port, protocol = "tcp" }]
    secrets = [
      { name = "RABBITMQ_DEFAULT_USER", valueFrom = "${var.secret_arns.rabbitmq}:username::" },
      { name = "RABBITMQ_DEFAULT_PASS", valueFrom = "${var.secret_arns.rabbitmq}:password::" },
    ]
    logConfiguration = { logDriver = "awslogs", options = local.log_options.rabbitmq }
  }])

  tags = merge(local.tags, { Service = "rabbitmq" })
}

# n8n: a first container copies the init scripts and workflows from the configuration bucket into shared
# volumes, n8n-init declares the RabbitMQ queues and imports credentials and workflows, then n8n starts.
resource "aws_ecs_task_definition" "n8n" {
  family                   = "${var.name_prefix}-n8n"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = data.aws_iam_role.lab.arn
  task_role_arn            = data.aws_iam_role.lab.arn

  volume {
    name = "n8n-data"
  }

  volume {
    name = "n8n-init"
  }

  volume {
    name = "n8n-workflows"
  }

  container_definitions = jsonencode([
    {
      name       = "config"
      image      = var.images.aws_cli
      essential  = false
      entryPoint = ["sh", "-c"]
      command = [join(" && ", [
        "aws s3 sync s3://${var.config_bucket}/data/n8n/init/ /init/",
        "aws s3 sync s3://${var.config_bucket}/data/n8n/workflows/ /workflows/",
        "chown -R 1000:1000 /n8n-data",
      ])]
      mountPoints = [
        { sourceVolume = "n8n-init", containerPath = "/init" },
        { sourceVolume = "n8n-workflows", containerPath = "/workflows" },
        { sourceVolume = "n8n-data", containerPath = "/n8n-data" },
      ]
      logConfiguration = { logDriver = "awslogs", options = local.log_options.n8n }
    },
    {
      name      = "n8n-init"
      image     = var.images.n8n
      essential = false
      # The SMTP secret says "mailpit" while the environment sends through its own Mailpit sandbox.
      entryPoint = ["sh", "-c"]
      command    = ["if [ \"$SMTP_HOST\" = mailpit ]; then export SMTP_HOST=\"$MAILPIT_HOST\"; fi; exec sh /init/import-workflows.sh"]
      dependsOn  = [{ containerName = "config", condition = "SUCCESS" }]
      environment = [
        { name = "MAILPIT_HOST", value = local.nlb_host },
        { name = "RABBITMQ_HOST", value = local.nlb_host },
        { name = "RABBITMQ_MANAGEMENT_URL", value = "http://${local.nlb_host}:15672" },
        { name = "N8N_DIAGNOSTICS_ENABLED", value = "false" },
      ]
      secrets = concat(local.n8n_secrets, [
        { name = "SMTP_HOST", valueFrom = "${var.secret_arns.smtp}:host::" },
        { name = "SMTP_PORT", valueFrom = "${var.secret_arns.smtp}:port::" },
        { name = "SMTP_USER", valueFrom = "${var.secret_arns.smtp}:username::" },
        { name = "SMTP_PASSWORD", valueFrom = "${var.secret_arns.smtp}:password::" },
      ])
      mountPoints = [
        { sourceVolume = "n8n-init", containerPath = "/init", readOnly = true },
        { sourceVolume = "n8n-workflows", containerPath = "/workflows", readOnly = true },
        { sourceVolume = "n8n-data", containerPath = "/home/node/.n8n" },
      ]
      logConfiguration = { logDriver = "awslogs", options = local.log_options.n8n }
    },
    {
      name         = "n8n"
      image        = var.images.n8n
      essential    = true
      dependsOn    = [{ containerName = "n8n-init", condition = "SUCCESS" }]
      portMappings = [{ containerPort = 5678, protocol = "tcp" }]
      environment = [
        { name = "GENERIC_TIMEZONE", value = "America/Guayaquil" },
        { name = "TZ", value = "America/Guayaquil" },
        { name = "N8N_DIAGNOSTICS_ENABLED", value = "false" },
        { name = "N8N_PERSONALIZATION_ENABLED", value = "false" },
        { name = "N8N_LISTEN_ADDRESS", value = "0.0.0.0" },
        { name = "N8N_BLOCK_ENV_ACCESS_IN_NODE", value = "false" },
      ]
      secrets = concat(local.n8n_secrets, [
        { name = "VOTASEGURO_MAIL_FROM", valueFrom = "${var.secret_arns.smtp}:from::" },
      ])
      mountPoints      = [{ sourceVolume = "n8n-data", containerPath = "/home/node/.n8n" }]
      logConfiguration = { logDriver = "awslogs", options = local.log_options.n8n }
    },
  ])

  tags = merge(local.tags, { Service = "n8n" })
}

locals {
  n8n_secrets = [
    { name = "N8N_ENCRYPTION_KEY", valueFrom = var.secret_arns.n8n },
    { name = "RABBITMQ_USER", valueFrom = "${var.secret_arns.rabbitmq}:username::" },
    { name = "RABBITMQ_PASSWORD", valueFrom = "${var.secret_arns.rabbitmq}:password::" },
  ]
}

resource "aws_ecs_task_definition" "mailpit" {
  family                   = "${var.name_prefix}-mailpit"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 256
  memory                   = 512
  execution_role_arn       = data.aws_iam_role.lab.arn
  task_role_arn            = data.aws_iam_role.lab.arn

  container_definitions = jsonencode([{
    name             = "mailpit"
    image            = var.images.mailpit
    essential        = true
    portMappings     = [for port in values(local.ports.mailpit) : { containerPort = port, protocol = "tcp" }]
    logConfiguration = { logDriver = "awslogs", options = local.log_options.mailpit }
  }])

  tags = merge(local.tags, { Service = "mailpit" })
}

resource "aws_ecs_task_definition" "observability" {
  family                   = "${var.name_prefix}-observability"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 1024
  memory                   = 2048
  execution_role_arn       = data.aws_iam_role.lab.arn
  task_role_arn            = data.aws_iam_role.lab.arn

  container_definitions = jsonencode([{
    name             = "observability"
    image            = var.images.observability
    essential        = true
    portMappings     = [for port in values(local.ports.observability) : { containerPort = port, protocol = "tcp" }]
    logConfiguration = { logDriver = "awslogs", options = local.log_options.observability }
  }])

  tags = merge(local.tags, { Service = "observability" })
}

# ---------------------------------------------------------------------------------------------------------
# ECS services on Fargate, one task each.
# ---------------------------------------------------------------------------------------------------------
locals {
  task_definitions = {
    rabbitmq      = aws_ecs_task_definition.rabbitmq.arn
    n8n           = aws_ecs_task_definition.n8n.arn
    mailpit       = aws_ecs_task_definition.mailpit.arn
    observability = aws_ecs_task_definition.observability.arn
  }
  # Container that publishes the ports of each service.
  containers = {
    rabbitmq      = "rabbitmq"
    n8n           = "n8n"
    mailpit       = "mailpit"
    observability = "observability"
  }
}

resource "aws_ecs_service" "support" {
  for_each = local.task_definitions

  name             = each.key
  cluster          = var.cluster_arn
  task_definition  = each.value
  desired_count    = 1
  launch_type      = "FARGATE"
  platform_version = "LATEST"

  # A single task: the old one stops before the new one starts (they would compete for the same queues).
  deployment_minimum_healthy_percent = 0
  deployment_maximum_percent         = 100
  health_check_grace_period_seconds  = 120

  network_configuration {
    subnets          = var.subnet_ids
    security_groups  = [aws_security_group.tasks.id]
    assign_public_ip = false
  }

  dynamic "load_balancer" {
    for_each = local.ports[each.key]

    content {
      target_group_arn = aws_lb_target_group.support[load_balancer.key].arn
      container_name   = local.containers[each.key]
      container_port   = load_balancer.value
    }
  }

  propagate_tags = "SERVICE"

  tags = merge(local.tags, { Service = each.key })

  depends_on = [aws_lb_listener.support]
}
