# Public entry of the backend: an HTTP API with CORS and throttling, connected to the internal load balancer
# through a VPC Link, so no node or database needs a public IP. JWT validation and the session rule stay in
# the api-gateway microservice (the tokens use HS256, which the API Gateway JWT authorizer does not accept).

locals {
  tags = merge(var.tags, { Component = "api-gateway" })
}

resource "aws_security_group" "vpc_link" {
  name        = "${var.name_prefix}-vpc-link-sg"
  description = "API Gateway VPC Link: outbound to the internal ALB only"
  vpc_id      = var.vpc_id

  egress {
    description     = "HTTP to the internal ALB"
    from_port       = 80
    to_port         = 80
    protocol        = "tcp"
    security_groups = [var.alb_security_group_id]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-vpc-link-sg" })
}

resource "aws_apigatewayv2_vpc_link" "this" {
  name               = "${var.name_prefix}-vpc-link"
  subnet_ids         = var.subnet_ids
  security_group_ids = [aws_security_group.vpc_link.id]

  tags = local.tags
}

resource "aws_apigatewayv2_api" "this" {
  name          = "${var.name_prefix}-api"
  protocol_type = "HTTP"
  description   = "VotaSeguro public API (${var.name_prefix})"

  # Same rules as the CORS configuration of the api-gateway microservice.
  cors_configuration {
    allow_origins  = var.cors_allowed_origins
    allow_methods  = ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"]
    allow_headers  = ["authorization", "content-type", "x-transaction-id"]
    expose_headers = ["x-transaction-id", "location", "retry-after", "content-disposition"]
    max_age        = 3600
  }

  tags = local.tags
}

resource "aws_apigatewayv2_integration" "alb" {
  api_id             = aws_apigatewayv2_api.this.id
  integration_type   = "HTTP_PROXY"
  integration_method = "ANY"
  integration_uri    = var.alb_listener_arn
  connection_type    = "VPC_LINK"
  connection_id      = aws_apigatewayv2_vpc_link.this.id

  # Bulk voter imports can take up to 30 seconds (the maximum of an HTTP API).
  timeout_milliseconds = 30000
}

# Only the versioned API is public: /actuator and any other path of the gateway stay inside the VPC.
resource "aws_apigatewayv2_route" "api_v1" {
  api_id    = aws_apigatewayv2_api.this.id
  route_key = "ANY /v1/{proxy+}"
  target    = "integrations/${aws_apigatewayv2_integration.alb.id}"
}

resource "aws_cloudwatch_log_group" "access" {
  name              = "/aws/apigateway/${var.name_prefix}-api"
  retention_in_days = var.log_retention_days

  tags = local.tags
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.this.id
  name        = "$default"
  auto_deploy = true

  default_route_settings {
    throttling_rate_limit  = var.throttling_rate_limit
    throttling_burst_limit = var.throttling_burst_limit
  }

  # One JSON line per request (status, latency, caller IP) in CloudWatch Logs.
  access_log_settings {
    destination_arn = aws_cloudwatch_log_group.access.arn
    format = jsonencode({
      requestId   = "$context.requestId"
      ip          = "$context.identity.sourceIp"
      method      = "$context.httpMethod"
      path        = "$context.path"
      status      = "$context.status"
      latencyMs   = "$context.responseLatency"
      integration = "$context.integrationStatus"
    })
  }

  tags = local.tags
}
