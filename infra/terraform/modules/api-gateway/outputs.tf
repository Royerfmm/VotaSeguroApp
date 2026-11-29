output "api_url" {
  description = "Public URL of the API; the apps use it as their API base URL."
  value       = aws_apigatewayv2_api.this.api_endpoint
}

output "api_id" {
  value = aws_apigatewayv2_api.this.id
}
