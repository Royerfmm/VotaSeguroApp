# k3s (lightweight Kubernetes) on EC2, as in the architecture:
#   server: control plane, in the first app subnet
#   data:   dedicated node for the database containers (PostgreSQL, MySQL), in the data subnet, with its own
#           EBS volume so the data survives if the instance is replaced. It only runs pods that tolerate its taint.
#   workers: microservice containers, in an Auto Scaling Group over both app subnets
# The nodes pull the Docker images of the microservices from ECR.

data "aws_region" "current" {}

data "aws_default_tags" "current" {}

locals {
  tags     = merge(var.tags, { Component = "k3s" })
  all_tags = merge(data.aws_default_tags.current.tags, local.tags)
  region   = data.aws_region.current.region
}

# ---------------------------------------------------------------------------------------------------------
# Cluster join token, kept in Secrets Manager. The nodes read it at boot through their instance profile,
# so it never appears in the EC2 user data.
# ---------------------------------------------------------------------------------------------------------
resource "random_password" "k3s_token" {
  length  = 48
  special = false
}

resource "aws_secretsmanager_secret" "k3s_token" {
  name                    = "${var.name_prefix}/k3s/token"
  description             = "Join token of the k3s cluster"
  recovery_window_in_days = var.secret_recovery_days

  tags = local.tags
}

resource "aws_secretsmanager_secret_version" "k3s_token" {
  secret_id     = aws_secretsmanager_secret.k3s_token.id
  secret_string = random_password.k3s_token.result
}

# ---------------------------------------------------------------------------------------------------------
# Security group shared by every node.
# ---------------------------------------------------------------------------------------------------------
resource "aws_security_group" "nodes" {
  name        = "${var.name_prefix}-k3s-nodes-sg"
  description = "k3s nodes: private, reachable only from the cluster, the bastion and the load balancer"
  vpc_id      = var.vpc_id

  egress {
    description = "Outbound traffic (through the NAT)"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-k3s-nodes-sg" })
}

resource "aws_vpc_security_group_ingress_rule" "intra_cluster" {
  security_group_id            = aws_security_group.nodes.id
  description                  = "All traffic between cluster nodes (API, kubelet, flannel, pods)"
  ip_protocol                  = "-1"
  referenced_security_group_id = aws_security_group.nodes.id
}

resource "aws_vpc_security_group_ingress_rule" "ssh_from_bastion" {
  security_group_id            = aws_security_group.nodes.id
  description                  = "SSH from the bastion"
  ip_protocol                  = "tcp"
  from_port                    = 22
  to_port                      = 22
  referenced_security_group_id = var.bastion_security_group_id
}

resource "aws_vpc_security_group_ingress_rule" "api_from_bastion" {
  security_group_id            = aws_security_group.nodes.id
  description                  = "Kubernetes API from the bastion (kubectl)"
  ip_protocol                  = "tcp"
  from_port                    = 6443
  to_port                      = 6443
  referenced_security_group_id = var.bastion_security_group_id
}

# ---------------------------------------------------------------------------------------------------------
# Control plane.
# ---------------------------------------------------------------------------------------------------------
resource "aws_instance" "server" {
  ami                    = var.ami_id
  instance_type          = var.server_instance_type
  subnet_id              = var.app_subnet_ids[0]
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.nodes.id]
  iam_instance_profile   = var.instance_profile_name

  metadata_options {
    http_tokens = "required"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 30
    encrypted   = true
    tags        = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-server-root" })
  }

  user_data = templatefile("${path.module}/templates/server.sh.tftpl", {
    region       = local.region
    token_secret = aws_secretsmanager_secret.k3s_token.arn
    k3s_channel  = var.k3s_channel
    k3s_version  = var.k3s_version
  })

  # A new token or version must not silently replace the control plane.
  lifecycle {
    ignore_changes = [ami, user_data]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-k3s-server", Role = "k3s-server" })

  depends_on = [aws_secretsmanager_secret_version.k3s_token]
}

# ---------------------------------------------------------------------------------------------------------
# Data node: runs the database containers on a dedicated EBS volume.
# ---------------------------------------------------------------------------------------------------------
data "aws_subnet" "data" {
  id = var.data_subnet_id
}

resource "aws_ebs_volume" "data" {
  availability_zone = data.aws_subnet.data.availability_zone
  size              = var.data_volume_size
  type              = "gp3"
  encrypted         = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-k3s-data-volume", Role = "database-storage" })
}

resource "aws_instance" "data" {
  ami                    = var.ami_id
  instance_type          = var.data_instance_type
  subnet_id              = var.data_subnet_id
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.nodes.id]
  iam_instance_profile   = var.instance_profile_name

  metadata_options {
    http_tokens = "required"
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 20
    encrypted   = true
    tags        = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-data-root" })
  }

  user_data = templatefile("${path.module}/templates/agent.sh.tftpl", {
    region         = local.region
    token_secret   = aws_secretsmanager_secret.k3s_token.arn
    server_ip      = aws_instance.server.private_ip
    k3s_channel    = var.k3s_channel
    k3s_version    = var.k3s_version
    node_role      = "data"
    data_volume_id = aws_ebs_volume.data.id
  })

  lifecycle {
    ignore_changes = [ami, user_data]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-k3s-data", Role = "k3s-data" })
}

resource "aws_volume_attachment" "data" {
  device_name = "/dev/sdf"
  volume_id   = aws_ebs_volume.data.id
  instance_id = aws_instance.data.id
}

# ---------------------------------------------------------------------------------------------------------
# Workers: Launch Template + Auto Scaling Group.
# ---------------------------------------------------------------------------------------------------------
resource "aws_launch_template" "worker" {
  name_prefix            = "${var.name_prefix}-k3s-worker-"
  image_id               = var.ami_id
  instance_type          = var.worker_instance_type
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.nodes.id]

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

  user_data = base64encode(templatefile("${path.module}/templates/agent.sh.tftpl", {
    region         = local.region
    token_secret   = aws_secretsmanager_secret.k3s_token.arn
    server_ip      = aws_instance.server.private_ip
    k3s_channel    = var.k3s_channel
    k3s_version    = var.k3s_version
    node_role      = "worker"
    data_volume_id = ""
  }))

  # Instances and volumes started by the Auto Scaling Group do not get the provider default tags on their own:
  # they are copied here so the cost report includes them.
  tag_specifications {
    resource_type = "instance"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-worker", Role = "k3s-worker" })
  }

  tag_specifications {
    resource_type = "volume"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-worker-root" })
  }

  tag_specifications {
    resource_type = "network-interface"
    tags          = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-worker-eni" })
  }

  tags = local.tags
}

resource "aws_autoscaling_group" "workers" {
  name                      = "${var.name_prefix}-k3s-workers"
  vpc_zone_identifier       = var.app_subnet_ids
  min_size                  = var.worker_min_size
  desired_capacity          = var.worker_desired_capacity
  max_size                  = var.worker_max_size
  health_check_type         = "EC2"
  health_check_grace_period = 300
  target_group_arns         = var.target_group_arns

  launch_template {
    id      = aws_launch_template.worker.id
    version = aws_launch_template.worker.latest_version
  }

  # A new launch template version replaces the workers one by one, keeping half of them running.
  instance_refresh {
    strategy = "Rolling"

    preferences {
      min_healthy_percentage = 50
    }
  }

  dynamic "tag" {
    for_each = merge(local.all_tags, { Name = "${var.name_prefix}-k3s-worker" })

    content {
      key                 = tag.key
      value               = tag.value
      propagate_at_launch = false
    }
  }

  depends_on = [aws_instance.server]
}

# Adds or removes workers to keep the average CPU near the target.
resource "aws_autoscaling_policy" "workers_cpu" {
  name                   = "${var.name_prefix}-k3s-workers-cpu"
  autoscaling_group_name = aws_autoscaling_group.workers.name
  policy_type            = "TargetTrackingScaling"

  target_tracking_configuration {
    predefined_metric_specification {
      predefined_metric_type = "ASGAverageCPUUtilization"
    }

    target_value = var.worker_cpu_target
  }
}
