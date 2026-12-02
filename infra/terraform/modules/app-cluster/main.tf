# Application hosts: EC2 instances in an Auto Scaling Group over both app subnets. Each host runs the
# microservices with Docker Compose and registers in the load balancer on the api-gateway port. The hosts keep
# no data, so the group can add, remove or replace them at any time. A deployment changes the image tag in SSM;
# each host checks it every minute and restarts its containers with the new images. AWS Academy does not allow
# instance refreshes: when the launch template changes, the pipeline replaces the old hosts one at a time
# (.github/scripts/replace-outdated-hosts.sh).

data "aws_region" "current" {}

data "aws_default_tags" "current" {}

locals {
  tags     = merge(var.tags, { Component = "app-hosts" })
  all_tags = merge(data.aws_default_tags.current.tags, local.tags)
}

resource "aws_security_group" "app" {
  name        = "${var.name_prefix}-app-hosts-sg"
  description = "Application hosts: API gateway port for the load balancer, SSH for the bastion"
  vpc_id      = var.vpc_id

  egress {
    description = "Outbound traffic (data host, ECR, AWS APIs through the NAT)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-app-hosts-sg" })
}

resource "aws_vpc_security_group_ingress_rule" "gateway_from_alb" {
  security_group_id            = aws_security_group.app.id
  description                  = "API gateway from the internal load balancer"
  ip_protocol                  = "tcp"
  from_port                    = var.gateway_port
  to_port                      = var.gateway_port
  referenced_security_group_id = var.alb_security_group_id
}

resource "aws_vpc_security_group_ingress_rule" "ssh_from_bastion" {
  security_group_id            = aws_security_group.app.id
  description                  = "SSH from the bastion"
  ip_protocol                  = "tcp"
  from_port                    = 22
  to_port                      = 22
  referenced_security_group_id = var.bastion_security_group_id
}

resource "aws_launch_template" "app" {
  name_prefix            = "${var.name_prefix}-app-host-"
  image_id               = var.ami_id
  instance_type          = var.instance_type
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.app.id]

  iam_instance_profile {
    name = var.instance_profile_name
  }

  metadata_options {
    http_tokens = "required"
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

  user_data = base64encode(templatefile("${path.module}/templates/app-host.sh.tftpl", {
    region                       = data.aws_region.current.region
    name_prefix                  = var.name_prefix
    config_bucket                = var.config_bucket
    config_version               = var.config_version
    compose_version              = var.compose_version
    data_host_ip                 = var.data_host_ip
    ecr_registry                 = var.ecr_registry
    web_url                      = var.web_url
    image_tag_parameter          = var.image_tag_parameter
    tracing_sampling_probability = var.tracing_sampling_probability
  }))

  # Instances and volumes started by the Auto Scaling Group do not get the provider default tags on their own:
  # they are copied here so the cost report includes them.
  tag_specifications {
    resource_type = "instance"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-app-host", Role = "app-host" })
  }

  tag_specifications {
    resource_type = "volume"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-app-host-root" })
  }

  tag_specifications {
    resource_type = "network-interface"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-app-host-eni" })
  }

  tags = local.tags
}

resource "aws_autoscaling_group" "app" {
  name                      = "${var.name_prefix}-app-hosts"
  vpc_zone_identifier       = var.subnet_ids
  min_size                  = var.min_size
  desired_capacity          = var.desired_capacity
  max_size                  = var.max_size
  target_group_arns         = var.target_group_arns
  health_check_type         = var.health_check_type
  health_check_grace_period = var.health_check_grace_period

  # With load balancer health checks, a new group starts with them suspended: before the first deployment the
  # hosts run no containers and would be replaced again and again. The pipeline resumes them once the hosts are
  # healthy (.github/scripts/resume-health-checks.sh); stop-env.ps1 and start-env.ps1 handle them afterwards.
  suspended_processes = var.health_check_type == "ELB" ? ["HealthCheck", "ReplaceUnhealthy"] : []

  launch_template {
    id      = aws_launch_template.app.id
    version = aws_launch_template.app.latest_version
  }

  lifecycle {
    ignore_changes = [suspended_processes]
  }

  dynamic "tag" {
    for_each = merge(local.all_tags, { Name = "${var.name_prefix}-app-host" })

    content {
      key                 = tag.key
      value               = tag.value
      propagate_at_launch = false
    }
  }
}

# Adds or removes hosts to keep the average CPU near the target.
resource "aws_autoscaling_policy" "cpu" {
  name                   = "${var.name_prefix}-app-hosts-cpu"
  autoscaling_group_name = aws_autoscaling_group.app.name
  policy_type            = "TargetTrackingScaling"

  target_tracking_configuration {
    predefined_metric_specification {
      predefined_metric_type = "ASGAverageCPUUtilization"
    }

    target_value = var.cpu_target
  }
}
