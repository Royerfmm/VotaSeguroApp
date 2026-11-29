output "server_instance_id" {
  value = aws_instance.server.id
}

output "server_private_ip" {
  value = aws_instance.server.private_ip
}

output "data_instance_id" {
  value = aws_instance.data.id
}

output "data_volume_id" {
  value = aws_ebs_volume.data.id
}

output "worker_asg_name" {
  value = aws_autoscaling_group.workers.name
}

output "nodes_security_group_id" {
  value = aws_security_group.nodes.id
}

output "ingress_node_port" {
  value = var.ingress_node_port
}
