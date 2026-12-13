output "host" {
  description = "DNS name of the support load balancer (RabbitMQ 5672, OTLP 4317/4318, SMTP 1025, consoles)."
  value       = aws_lb.support.dns_name
}

output "service_names" {
  value = keys(local.task_definitions)
}
