output "instance_id" {
  value = aws_instance.bastion.id
}

output "public_dns" {
  description = "Public DNS name of the bastion (it may change after a stop and start)."
  value       = aws_instance.bastion.public_dns
}

output "security_group_id" {
  value = aws_security_group.bastion.id
}
