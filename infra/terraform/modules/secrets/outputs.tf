output "secret_arns" {
  description = "ARN of every secret, by name."
  value = merge(
    {
      jwt      = aws_secretsmanager_secret.jwt.arn
      rabbitmq = aws_secretsmanager_secret.rabbitmq.arn
      n8n      = aws_secretsmanager_secret.n8n.arn
      admin    = aws_secretsmanager_secret.admin.arn
      smtp     = aws_secretsmanager_secret.smtp.arn
    },
    { for secret in aws_secretsmanager_secret.qa_automation : "qa-automation" => secret.arn },
    { for name, secret in aws_secretsmanager_secret.database : "${name}-database" => secret.arn }
  )
}

output "database_passwords" {
  description = "Password of each database user, by microservice."
  value       = { for name, password in random_password.database : name => password.result }
  sensitive   = true
}
