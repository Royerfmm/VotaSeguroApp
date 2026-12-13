# Public entry of the backend: an HTTP API with CORS and throttling, connected to the internal load balancer
# through a VPC Link, so no node or database needs a public IP. A Lambda authorizer checks the token and the
# single-session rule before a request reaches a microservice (the tokens use HS256, which the built-in JWT
# authorizer of API Gateway does not accept). The load balancer routes each path to its microservice.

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

  # The caller's address for the login rate limit of auth. API Gateway overwrites the header, so a client
  # cannot send its own value.
  request_parameters = {
    "overwrite:header.${var.client_ip_header}" = "$context.identity.sourceIp"
  }
}

# ---------------------------------------------------------------------------------------------------------
# Lambda authorizer (infra/lambda/session-authorizer).
# ---------------------------------------------------------------------------------------------------------
data "archive_file" "authorizer" {
  type        = "zip"
  source_file = "${var.authorizer_source_dir}/index.mjs"
  output_path = "${path.root}/.build/session-authorizer.zip"
}

resource "aws_security_group" "authorizer" {
  name        = "${var.name_prefix}-authorizer-sg"
  description = "Lambda authorizer: session check in auth and HTTPS to AWS APIs"
  vpc_id      = var.vpc_id

  egress {
    description     = "Session check in the auth service through the internal ALB"
    from_port       = var.auth_port
    to_port         = var.auth_port
    protocol        = "tcp"
    security_groups = [var.alb_security_group_id]
  }

  egress {
    description = "Secrets Manager (through the NAT Gateway)"
    from_port   = 443
    to_port     = 443
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = merge(local.tags, { Name = "${var.name_prefix}-authorizer-sg" })
}

resource "aws_cloudwatch_log_group" "authorizer" {
  name              = "/aws/lambda/${var.name_prefix}-session-authorizer"
  retention_in_days = var.log_retention_days

  tags = local.tags
}

resource "aws_lambda_function" "authorizer" {
  function_name    = "${var.name_prefix}-session-authorizer"
  description      = "Checks the token and the session of every API request"
  role             = var.lambda_role_arn
  runtime          = "nodejs22.x"
  handler          = "index.handler"
  filename         = data.archive_file.authorizer.output_path
  source_code_hash = data.archive_file.authorizer.output_base64sha256
  memory_size      = 256
  timeout          = 5

  vpc_config {
    subnet_ids         = var.subnet_ids
    security_group_ids = [aws_security_group.authorizer.id]
  }

  environment {
    variables = {
      JWT_SECRET_ID         = var.jwt_secret_arn
      SESSION_CHECK_URL     = var.session_check_url
      SESSION_CACHE_SECONDS = tostring(var.authorizer_cache_seconds)
    }
  }

  logging_config {
    log_format = "Text"
    log_group  = aws_cloudwatch_log_group.authorizer.name
  }

  tags = local.tags
}

resource "aws_lambda_permission" "authorizer" {
  statement_id  = "AllowApiGatewayInvoke"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.authorizer.function_name
  principal     = "apigateway.amazonaws.com"
  source_arn    = "${aws_apigatewayv2_api.this.execution_arn}/authorizers/*"
}

resource "aws_apigatewayv2_authorizer" "session" {
  api_id                            = aws_apigatewayv2_api.this.id
  name                              = "session"
  authorizer_type                   = "REQUEST"
  authorizer_uri                    = aws_lambda_function.authorizer.invoke_arn
  authorizer_payload_format_version = "2.0"
  enable_simple_responses           = true
  identity_sources                  = ["$request.header.Authorization"]
  # Answers are cached per token; a denied request gets 403 and a request without a token gets 401.
  authorizer_result_ttl_in_seconds = var.authorizer_cache_seconds
}

# ---------------------------------------------------------------------------------------------------------
# Routes. Only the versioned API is public: /actuator and any other path stay inside the VPC.
# ---------------------------------------------------------------------------------------------------------

# One route per method instead of ANY: an ANY route would also catch the CORS preflight (OPTIONS), which then
# reaches the authorizer or the service and fails. Without an OPTIONS route, API Gateway answers the preflight
# itself with the CORS configuration above.
locals {
  methods = ["GET", "POST", "PUT", "PATCH", "DELETE"]
}

# The auth service checks its own endpoints (login has no token yet, and it answers 401 when a session ended).
resource "aws_apigatewayv2_route" "auth" {
  for_each = toset(local.methods)

  api_id    = aws_apigatewayv2_api.this.id
  route_key = "${each.key} /v1/auth/{proxy+}"
  target    = "integrations/${aws_apigatewayv2_integration.alb.id}"
}

resource "aws_apigatewayv2_route" "api_v1" {
  for_each = toset(local.methods)

  api_id             = aws_apigatewayv2_api.this.id
  route_key          = "${each.key} /v1/{proxy+}"
  target             = "integrations/${aws_apigatewayv2_integration.alb.id}"
  authorization_type = "CUSTOM"
  authorizer_id      = aws_apigatewayv2_authorizer.session.id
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
