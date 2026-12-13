output "cluster_arn" {
  value = aws_ecs_cluster.this.arn
}

output "cluster_name" {
  value = aws_ecs_cluster.this.name
}

output "task_security_group_id" {
  description = "Security group of the microservice tasks (clients of RDS)."
  value       = aws_security_group.tasks.id
}

output "host_security_group_id" {
  value = aws_security_group.hosts.id
}

output "asg_names" {
  value = { for name, asg in aws_autoscaling_group.host : name => asg.name }
}
