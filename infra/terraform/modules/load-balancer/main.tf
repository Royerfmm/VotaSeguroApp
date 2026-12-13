# Internal Application Load Balancer with one target group per microservice (ECS tasks, by IP):
#   port 80         -> public API from API Gateway (through a VPC Link), routed to a service by path
#   port of service -> that service, for the calls between microservices (for example auth on 8081)
# It also spreads the traffic over the tasks of a service when it has more than one.

locals {
  tags  = merge(var.tags, { Component = "load-balancer" })
  ports = [for port in values(var.services) : port]

  # A listener rule accepts at most 5 path patterns, so longer lists are split over several rules.
  public_rules = flatten([
    for service in sort(keys(var.public_paths)) : [
      for chunk in chunklist(var.public_paths[service], 5) : { service = service, paths = chunk }
    ]
  ])
}

data "aws_vpc" "this" {
  id = var.vpc_id
}

# Its description stays as first created: changing it replaces the group, and the ALB holds this one.
resource "aws_security_group" "alb" {
  name        = "${var.name_prefix}-alb-sg"
  description = "Internal ALB: HTTP from inside the VPC (API Gateway VPC Link)"
  vpc_id      = var.vpc_id

  ingress {
    description = "Public API from the VPC Link"
    from_port   = 80
    to_port     = 80
    protocol    = "tcp"
    cidr_blocks = [data.aws_vpc.this.cidr_block]
  }

  ingress {
    description = "Calls between microservices"
    from_port   = min(local.ports...)
    to_port     = max(local.ports...)
    protocol    = "tcp"
    cidr_blocks = [data.aws_vpc.this.cidr_block]
  }

  egress {
    description = "To the microservice tasks"
    from_port   = min(local.ports...)
    to_port     = max(local.ports...)
    protocol    = "tcp"
    cidr_blocks = [data.aws_vpc.this.cidr_block]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-alb-sg" })
}

resource "aws_lb" "this" {
  name               = "${var.name_prefix}-alb"
  internal           = true
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb.id]
  subnets            = var.subnet_ids
  idle_timeout       = 60

  drop_invalid_header_fields = true

  tags = merge(local.tags, { Name = "${var.name_prefix}-alb" })
}

resource "aws_lb_target_group" "service" {
  for_each = var.services

  # Target group names allow 32 characters at most.
  name                 = substr("${var.name_prefix}-${each.key}", 0, 32)
  port                 = each.value
  protocol             = "HTTP"
  vpc_id               = var.vpc_id
  target_type          = "ip"
  deregistration_delay = 30

  health_check {
    path                = var.health_check_path
    matcher             = "200"
    interval            = 15
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-${each.key}-tg", Service = each.key })
}

resource "aws_lb_listener" "http" {
  load_balancer_arn = aws_lb.this.arn
  port              = 80
  protocol          = "HTTP"

  # A path no microservice owns.
  default_action {
    type = "fixed-response"

    fixed_response {
      content_type = "application/json"
      status_code  = "404"
      message_body = jsonencode({ status = 404, title = "Not found", code = "NOT_FOUND" })
    }
  }

  tags = local.tags
}

resource "aws_lb_listener_rule" "public" {
  for_each = { for index, rule in local.public_rules : tostring(index) => rule }

  listener_arn = aws_lb_listener.http.arn
  priority     = 10 + tonumber(each.key)

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.service[each.value.service].arn
  }

  condition {
    path_pattern {
      values = each.value.paths
    }
  }

  tags = merge(local.tags, { Service = each.value.service })
}

resource "aws_lb_listener" "service" {
  for_each = var.services

  load_balancer_arn = aws_lb.this.arn
  port              = each.value
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.service[each.key].arn
  }

  tags = merge(local.tags, { Service = each.key })
}

# Target group of the old api-gateway hosts. Terraform would delete it before the port 80 listener stops using
# it, so it is only dropped from the state; the empty group costs nothing and can be deleted by hand.
removed {
  from = aws_lb_target_group.gateway

  lifecycle {
    destroy = false
  }
}
