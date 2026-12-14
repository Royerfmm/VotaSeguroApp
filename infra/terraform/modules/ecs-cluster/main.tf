# Amazon ECS on EC2: one cluster per environment and one Auto Scaling Group of ECS hosts per microservice, so
# each microservice has its own instance(s). Every host declares the service it runs (instance attribute
# "service") and the ECS service of that microservice only places its tasks there. Tasks use awsvpc networking
# (an ENI and a private IP each) and register in their target group of the internal load balancer.
#
# Deployments: the pipeline registers a new task definition revision with the new image and updates the ECS
# service (rolling update: the new task must be healthy in the load balancer before the old one stops).
# Terraform builds its own revision with the image tag stored in SSM, so both stay in step.
# AWS Academy does not allow creating IAM roles: tasks and hosts use LabRole and LabInstanceProfile.

data "aws_region" "current" {}

data "aws_default_tags" "current" {}

data "aws_iam_role" "lab" {
  name = var.lab_role_name
}

data "aws_ssm_parameter" "ecs_ami" {
  name = "/aws/service/ecs/optimized-ami/amazon-linux-2023/recommended/image_id"
}

locals {
  tags     = merge(var.tags, { Component = "ecs" })
  all_tags = merge(data.aws_default_tags.current.tags, local.tags)
  ami_id   = nonsensitive(data.aws_ssm_parameter.ecs_ami.value)
}

resource "aws_ecs_cluster" "this" {
  name = var.name_prefix

  setting {
    name  = "containerInsights"
    value = var.container_insights ? "enabled" : "disabled"
  }

  tags = merge(local.tags, { Name = var.name_prefix })
}

# ---------------------------------------------------------------------------------------------------------
# Security groups: hosts (the ECS agent and SSH from the bastion) and tasks (traffic from the load balancer).
# ---------------------------------------------------------------------------------------------------------
resource "aws_security_group" "hosts" {
  name        = "${var.name_prefix}-ecs-hosts-sg"
  description = "ECS hosts: SSH from the bastion, outbound to ECS, ECR and CloudWatch"
  vpc_id      = var.vpc_id

  egress {
    description = "Outbound traffic (through the NAT Gateway)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-ecs-hosts-sg" })
}

resource "aws_vpc_security_group_ingress_rule" "ssh_from_bastion" {
  security_group_id            = aws_security_group.hosts.id
  description                  = "SSH from the bastion"
  ip_protocol                  = "tcp"
  from_port                    = 22
  to_port                      = 22
  referenced_security_group_id = var.bastion_security_group_id
}

resource "aws_security_group" "tasks" {
  name        = "${var.name_prefix}-ecs-tasks-sg"
  description = "Microservice tasks: their port from the load balancer, outbound to databases and AWS APIs"
  vpc_id      = var.vpc_id

  egress {
    description = "Outbound traffic (RDS, broker, load balancer, AWS APIs through the NAT Gateway)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-ecs-tasks-sg" })
}

resource "aws_vpc_security_group_ingress_rule" "task_from_alb" {
  for_each = var.services

  security_group_id            = aws_security_group.tasks.id
  description                  = "${each.key} from the internal load balancer"
  ip_protocol                  = "tcp"
  from_port                    = each.value.port
  to_port                      = each.value.port
  referenced_security_group_id = var.alb_security_group_id
}

# ---------------------------------------------------------------------------------------------------------
# One Auto Scaling Group of ECS hosts per microservice.
# ---------------------------------------------------------------------------------------------------------
resource "aws_launch_template" "host" {
  for_each = var.services

  name_prefix            = "${var.name_prefix}-${each.key}-"
  image_id               = local.ami_id
  instance_type          = each.value.instance_type
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.hosts.id]

  iam_instance_profile {
    name = var.instance_profile_name
  }

  # Burstable hosts in standard mode slow down to their baseline once the CPU credits run out.
  credit_specification {
    cpu_credits = var.cpu_credits
  }

  metadata_options {
    http_tokens = "required"
    # Tasks with awsvpc networking cannot reach the host metadata; one hop is enough for the ECS agent.
    http_put_response_hop_limit = 1
  }

  block_device_mappings {
    device_name = "/dev/xvda"

    ebs {
      volume_type           = "gp3"
      volume_size           = 30
      encrypted             = true
      delete_on_termination = true
    }
  }

  user_data = base64encode(templatefile("${path.module}/templates/ecs-host.sh.tftpl", {
    cluster_name = aws_ecs_cluster.this.name
    service      = each.key
  }))

  # Instances and volumes started by the Auto Scaling Group do not get the provider default tags on their own:
  # they are copied here so the cost report includes them.
  tag_specifications {
    resource_type = "instance"
    tags = merge(local.all_tags, {
      Name = "${var.name_prefix}-${each.key}-host", Role = "ecs-host", Service = each.key
    })
  }

  tag_specifications {
    resource_type = "volume"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-${each.key}-host-root", Service = each.key })
  }

  tag_specifications {
    resource_type = "network-interface"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-${each.key}-host-eni", Service = each.key })
  }

  tags = merge(local.tags, { Service = each.key })

  # A new ECS-optimized AMI is published often; picking it up would make every host outdated. Hosts get a new
  # AMI when the launch template changes for another reason, or by tainting it.
  lifecycle {
    ignore_changes = [image_id]
  }
}

resource "aws_autoscaling_group" "host" {
  for_each = var.services

  name                      = "${var.name_prefix}-${each.key}-hosts"
  vpc_zone_identifier       = var.subnet_ids
  min_size                  = each.value.instance_count
  desired_capacity          = each.value.instance_count
  max_size                  = each.value.instance_count
  health_check_type         = "EC2"
  health_check_grace_period = 300

  launch_template {
    id      = aws_launch_template.host[each.key].id
    version = aws_launch_template.host[each.key].latest_version
  }

  dynamic "tag" {
    for_each = merge(local.all_tags, { Name = "${var.name_prefix}-${each.key}-hosts", Service = each.key })

    content {
      key                 = tag.key
      value               = tag.value
      propagate_at_launch = false
    }
  }
}

# ---------------------------------------------------------------------------------------------------------
# Task definition and ECS service of each microservice.
# ---------------------------------------------------------------------------------------------------------
resource "aws_cloudwatch_log_group" "service" {
  for_each = var.services

  name              = "/ecs/${var.name_prefix}/${each.key}"
  retention_in_days = var.log_retention_days

  tags = merge(local.tags, { Service = each.key })
}

resource "aws_ecs_task_definition" "service" {
  for_each = var.services

  family                   = "${var.name_prefix}-${each.key}"
  requires_compatibilities = ["EC2"]
  network_mode             = "awsvpc"
  execution_role_arn       = data.aws_iam_role.lab.arn
  task_role_arn            = data.aws_iam_role.lab.arn

  container_definitions = jsonencode([{
    name              = each.key
    image             = "${var.image_registry}/votaseguro/${each.key}:${var.image_tag}"
    essential         = true
    memoryReservation = each.value.memory_reservation
    memory            = each.value.memory
    portMappings      = [{ containerPort = each.value.port, protocol = "tcp" }]
    environment       = [for name in sort(keys(each.value.environment)) : { name = name, value = each.value.environment[name] }]
    secrets           = [for name in sort(keys(each.value.secrets)) : { name = name, valueFrom = each.value.secrets[name] }]
    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.service[each.key].name
        awslogs-region        = data.aws_region.current.region
        awslogs-stream-prefix = each.key
      }
    }
  }])

  tags = merge(local.tags, { Service = each.key })
}

resource "aws_ecs_service" "service" {
  for_each = var.services

  name            = each.key
  cluster         = aws_ecs_cluster.this.id
  task_definition = aws_ecs_task_definition.service[each.key].arn
  desired_count   = each.value.instance_count
  launch_type     = "EC2"

  # Rolling update: with one host, the new task starts next to the old one (two ENIs fit on each host) and the
  # old one stops once the new one is healthy. With two or more hosts, one old task stops first, so a new task
  # always finds room. A deployment that never gets healthy goes back to the previous revision.
  deployment_minimum_healthy_percent = each.value.instance_count > 1 ? 50 : 100
  deployment_maximum_percent         = 200
  health_check_grace_period_seconds  = 180

  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  network_configuration {
    subnets         = var.subnet_ids
    security_groups = [aws_security_group.tasks.id]
  }

  load_balancer {
    target_group_arn = var.target_group_arns[each.key]
    container_name   = each.key
    container_port   = each.value.port
  }

  placement_constraints {
    type       = "memberOf"
    expression = "attribute:service == ${each.key}"
  }

  # One task per host when there are enough hosts: two tasks on the same host would share its CPU while the
  # other host sits idle. ECS rebalancing across zones is off because each service only has its own hosts, and
  # a rebalance that cannot find room keeps the deployment in progress.
  ordered_placement_strategy {
    type  = "spread"
    field = "instanceId"
  }

  availability_zone_rebalancing = "DISABLED"

  propagate_tags = "SERVICE"

  tags = merge(local.tags, { Service = each.key })

  depends_on = [var.listener_ids]
}
