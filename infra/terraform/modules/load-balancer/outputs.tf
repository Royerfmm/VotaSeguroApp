output "listener_arn" {
  description = "Listener on port 80 (public API), target of the API Gateway integration."
  value       = aws_lb_listener.http.arn
}

output "target_group_arns" {
  value = { for name, tg in aws_lb_target_group.service : name => tg.arn }
}

output "security_group_id" {
  value = aws_security_group.alb.id
}

output "dns_name" {
  value = aws_lb.this.dns_name
}

# The listeners must exist before an ECS service registers tasks in their target groups.
output "listener_ids" {
  value = concat([aws_lb_listener.http.id], [for l in aws_lb_listener.service : l.id], [for r in aws_lb_listener_rule.public : r.id])
}
